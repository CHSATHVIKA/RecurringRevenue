package com.klef.sdp.service;

import com.klef.sdp.client.PaymentClient;
import com.klef.sdp.client.UserClient;
import com.klef.sdp.dto.*;
import com.klef.sdp.entity.Subscription;
import com.klef.sdp.entity.SubscriptionStatus;
import com.klef.sdp.exception.ResourceNotFoundException;
import com.klef.sdp.repository.SubscriptionHistoryRepository;
import com.klef.sdp.repository.SubscriptionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

// Unit tests: only the business logic, every dependency is a Mockito mock
class SubscriptionServiceImplTest {

    SubscriptionRepository repository = mock(SubscriptionRepository.class);
    SubscriptionHistoryRepository historyRepository = mock(SubscriptionHistoryRepository.class);
    UserClient userClient = mock(UserClient.class);
    PaymentClient paymentClient = mock(PaymentClient.class);

    SubscriptionServiceImpl service =
            new SubscriptionServiceImpl(repository, userClient, paymentClient, historyRepository);

    @BeforeEach
    void setUp() {
        // save() returns the same object and gives it an id
        when(repository.save(any(Subscription.class))).thenAnswer(inv -> {
            Subscription s = inv.getArgument(0);
            if (s.getSubscriptionId() == null) {
                s.setSubscriptionId(1L);
            }
            return s;
        });
        when(userClient.getUserById(anyLong())).thenReturn(new UserResponse());
    }

    private void paymentReturns(String status) {
        PaymentResponseDto response = new PaymentResponseDto();
        response.setStatus(status);
        when(paymentClient.processPayment(any())).thenReturn(response);
    }

    private Subscription activeSubscription(String plan, LocalDate endDate, boolean autoRenew) {
        Subscription s = new Subscription();
        s.setSubscriptionId(5L);
        s.setUserId(1L);
        s.setPlanName(plan);
        s.setStartDate(endDate.minusMonths(1));
        s.setEndDate(endDate);
        s.setStatus(SubscriptionStatus.ACTIVE);
        s.setAutoRenew(autoRenew);
        s.setAmount(PlanCatalog.monthlyPrice(plan));
        s.setCurrency("USD");
        return s;
    }

    // 1. Payment succeeds -> ACTIVE, plan price used, auto-renew on, history recorded
    @Test
    void createActivatesWhenPaymentSucceeds() {
        paymentReturns("SUCCESS");

        SubscriptionResponse response =
                service.createSubscription(new SubscriptionRequest(1L, "premium", null, null));

        assertEquals(SubscriptionStatus.ACTIVE, response.getStatus());
        assertEquals("PREMIUM", response.getPlanName());
        assertEquals(new BigDecimal("49.99"), response.getAmount());
        assertTrue(response.isAutoRenew());
        assertEquals(LocalDate.now().plusMonths(1), response.getEndDate());
    }

    // 2. Payment fails -> PAYMENT_FAILED
    @Test
    void createFailsWhenPaymentFails() {
        paymentReturns("FAILED");

        SubscriptionResponse response =
                service.createSubscription(new SubscriptionRequest(1L, "BASIC", null, null));

        assertEquals(SubscriptionStatus.PAYMENT_FAILED, response.getStatus());
    }

    // 3. Unknown user -> 404 and nothing is saved
    @Test
    void createRejectsUnknownUser() {
        when(userClient.getUserById(99L)).thenReturn(null);

        assertThrows(ResourceNotFoundException.class,
                () -> service.createSubscription(new SubscriptionRequest(99L, "BASIC", null, null)));
        verify(repository, never()).save(any());
    }

    // 4. Cancelling twice -> 409 conflict
    @Test
    void cancelTwiceIsRejected() {
        Subscription s = activeSubscription("BASIC", LocalDate.now().plusDays(10), true);
        when(repository.findById(5L)).thenReturn(Optional.of(s));

        service.cancelSubscription(5L);

        assertEquals(SubscriptionStatus.CANCELLED, s.getStatus());
        assertFalse(s.isAutoRenewEnabled());
        assertThrows(IllegalStateException.class, () -> service.cancelSubscription(5L));
    }

    // 5. Auto-renewal charges and moves the billing period one month forward
    @Test
    void autoRenewalChargesAndExtends() {
        paymentReturns("SUCCESS");
        Subscription due = activeSubscription("STANDARD", LocalDate.now(), true);
        when(repository.findDueForAutoRenewal(eq(SubscriptionStatus.ACTIVE), any())).thenReturn(List.of(due));

        int renewed = service.processAutoRenewals();

        assertEquals(1, renewed);
        assertEquals(SubscriptionStatus.ACTIVE, due.getStatus());
        assertEquals(LocalDate.now().plusDays(1).plusMonths(1), due.getEndDate());
        assertEquals(1, due.getRenewalCountOrZero());
        assertEquals("AUTO_RENEWED", due.getHistory().get(due.getHistory().size() - 1).getAction());
    }

    // 6. Auto-renewal payment fails -> PAYMENT_FAILED (dunning)
    @Test
    void autoRenewalFailureMarksPaymentFailed() {
        paymentReturns("FAILED");
        Subscription due = activeSubscription("STANDARD", LocalDate.now(), true);
        when(repository.findDueForAutoRenewal(eq(SubscriptionStatus.ACTIVE), any())).thenReturn(List.of(due));

        assertEquals(0, service.processAutoRenewals());
        assertEquals(SubscriptionStatus.PAYMENT_FAILED, due.getStatus());
    }

    // 7. Analytics: MRR, ARR, ARPU, churn and plan breakdown
    @Test
    void analyticsCalculatesRecurringRevenue() {
        Subscription basic = activeSubscription("BASIC", LocalDate.now().plusDays(3), true);       // 9.99
        Subscription premium = activeSubscription("PREMIUM", LocalDate.now().plusDays(20), false); // 49.99
        premium.setUserId(2L);
        Subscription cancelled = activeSubscription("BASIC", LocalDate.now(), false);
        cancelled.setStatus(SubscriptionStatus.CANCELLED);
        Subscription expired = activeSubscription("BASIC", LocalDate.now(), false);
        expired.setStatus(SubscriptionStatus.EXPIRED);

        when(repository.findAll()).thenReturn(List.of(basic, premium, cancelled, expired));
        when(repository.findByStatusAndEndDateBetweenOrderByEndDateAsc(any(), any(), any()))
                .thenReturn(List.of(basic));
        when(paymentClient.getRevenueSummary()).thenReturn(Map.of("totalCollected", 59.98));

        RevenueAnalyticsResponse analytics = service.getRevenueAnalytics();

        assertEquals(new BigDecimal("59.98"), analytics.getMrr());
        assertEquals(new BigDecimal("719.76"), analytics.getArr());
        assertEquals(new BigDecimal("29.99"), analytics.getArpu());
        assertEquals(2, analytics.getActiveSubscriptions());
        assertEquals(50.0, analytics.getChurnRatePercent());
        assertEquals(1, analytics.getAutoRenewEnabled());
        assertEquals(1, analytics.getPlanBreakdown().get("PREMIUM").getActiveCount());
        assertEquals(1, analytics.getUpcomingRenewals().size());
        assertEquals(59.98, analytics.getCollectedRevenue().get("totalCollected"));
    }

    // 8. Invalid upcoming-renewals window
    @Test
    void upcomingRenewalsRejectsBadWindow() {
        assertThrows(IllegalArgumentException.class, () -> service.getUpcomingRenewals(0));
    }

    // 9. Plan catalog
    @Test
    void planCatalogPrices() {
        assertEquals(new BigDecimal("9.99"), PlanCatalog.monthlyPrice("basic"));
        assertEquals(new BigDecimal("99.99"), PlanCatalog.monthlyPrice("ENTERPRISE"));
        assertEquals(PlanCatalog.DEFAULT_PRICE, PlanCatalog.monthlyPrice(null));
    }
}
