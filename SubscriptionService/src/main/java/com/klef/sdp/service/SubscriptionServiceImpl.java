package com.klef.sdp.service;

import com.klef.sdp.client.PaymentClient;
import com.klef.sdp.client.UserClient;
import com.klef.sdp.dto.*;
import com.klef.sdp.entity.Subscription;
import com.klef.sdp.entity.SubscriptionHistory;
import com.klef.sdp.entity.SubscriptionStatus;
import com.klef.sdp.exception.ResourceNotFoundException;
import com.klef.sdp.repository.SubscriptionHistoryRepository;
import com.klef.sdp.repository.SubscriptionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
@Transactional
public class SubscriptionServiceImpl implements SubscriptionService {

    private static final String DEFAULT_CURRENCY = "USD";

    private final SubscriptionRepository subscriptionRepository;
    private final UserClient userClient;
    private final PaymentClient paymentClient;
    private final SubscriptionHistoryRepository historyRepository;

    public SubscriptionServiceImpl(
            SubscriptionRepository subscriptionRepository,
            UserClient userClient,
            PaymentClient paymentClient,
            SubscriptionHistoryRepository historyRepository) {

        this.subscriptionRepository = subscriptionRepository;
        this.userClient = userClient;
        this.paymentClient = paymentClient;
        this.historyRepository = historyRepository;
    }

    // =====================================================================
    // CRUD
    // =====================================================================

    @Override
    public SubscriptionResponse createSubscription(SubscriptionRequest request) {

        // 1. Verify that the user exists in UserService
        verifyUserExists(request.getUserId());

        // 2. Create initial subscription in PENDING_PAYMENT state
        Subscription subscription = new Subscription();
        subscription.setUserId(request.getUserId());
        subscription.setPlanName(PlanCatalog.normalize(request.getPlanName()));
        subscription.setStartDate(request.getStartDate() != null ? request.getStartDate() : LocalDate.now());
        subscription.setEndDate(request.getEndDate() != null ? request.getEndDate() : subscription.getStartDate().plusMonths(1));
        subscription.setAmount(request.getAmount() != null ? request.getAmount() : PlanCatalog.monthlyPrice(request.getPlanName()));
        subscription.setCurrency(hasText(request.getCurrency()) ? request.getCurrency().toUpperCase() : DEFAULT_CURRENCY);
        subscription.setAutoRenew(request.getAutoRenew() == null || request.getAutoRenew());
        subscription.setRenewalCount(0);
        subscription.setStatus(SubscriptionStatus.PENDING_PAYMENT);
        subscription.addHistory("CREATED", "Plan " + subscription.getPlanName());

        Subscription saved = subscriptionRepository.save(subscription);

        // 3. First payment through PaymentService (fallback returns FAILED if it is down)
        PaymentMode mode = request.getPaymentMode() != null ? request.getPaymentMode() : PaymentMode.SUCCESS;

        if (charge(saved, mode)) {
            saved.setStatus(SubscriptionStatus.ACTIVE);
            saved.addHistory("ACTIVATED", "First payment of " + saved.getAmount() + " " + saved.getCurrency() + " succeeded");
        } else {
            saved.setStatus(SubscriptionStatus.PAYMENT_FAILED);
            saved.addHistory("PAYMENT_FAILED", "First payment failed");
        }

        return convertToResponse(subscriptionRepository.save(saved));
    }

    @Override
    @Transactional(readOnly = true)
    public SubscriptionResponse getSubscriptionById(Long id) {
        return convertToResponse(findOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubscriptionResponse> getAllSubscriptions() {

        return subscriptionRepository.findAll()
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubscriptionResponse> getSubscriptionsByUserId(Long userId) {

        return subscriptionRepository.findByUserId(userId)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    @Override
    public SubscriptionResponse updateSubscription(Long id, SubscriptionRequest request) {

        Subscription subscription = findOrThrow(id);

        // Verify that the updated user exists in UserService
        verifyUserExists(request.getUserId());

        subscription.setUserId(request.getUserId());
        subscription.setPlanName(PlanCatalog.normalize(request.getPlanName()));

        if (request.getStartDate() != null) {
            subscription.setStartDate(request.getStartDate());
        }
        if (request.getEndDate() != null) {
            subscription.setEndDate(request.getEndDate());
        }
        if (request.getAmount() != null) {
            subscription.setAmount(request.getAmount());
        }
        if (hasText(request.getCurrency())) {
            subscription.setCurrency(request.getCurrency().toUpperCase());
        }
        if (request.getAutoRenew() != null) {
            subscription.setAutoRenew(request.getAutoRenew());
        }

        if (!subscription.getEndDate().isAfter(subscription.getStartDate())) {
            throw new IllegalArgumentException("endDate must be after startDate");
        }

        subscription.addHistory("UPDATED", "Plan " + subscription.getPlanName());

        return convertToResponse(subscriptionRepository.save(subscription));
    }

    @Override
    public void cancelSubscription(Long id) {

        Subscription subscription = findOrThrow(id);

        if (subscription.getStatus() == SubscriptionStatus.CANCELLED) {
            throw new IllegalStateException("Subscription " + id + " is already cancelled");
        }

        subscription.setStatus(SubscriptionStatus.CANCELLED);
        subscription.setAutoRenew(false);
        subscription.addHistory("CANCELLED", "Cancelled by user");

        subscriptionRepository.save(subscription);
    }

    @Override
    public void deleteSubscription(Long id) {

        // cascade = ALL removes its history rows too
        subscriptionRepository.delete(findOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubscriptionHistoryResponse> getSubscriptionHistory(Long id) {

        if (!subscriptionRepository.existsById(id)) {
            throw new ResourceNotFoundException("Subscription not found with id: " + id);
        }

        return historyRepository.findBySubscriptionSubscriptionIdOrderByCreatedAtAsc(id)
                .stream()
                .map(this::convertToHistoryResponse)
                .toList();
    }

    // =====================================================================
    // Billing cycle
    // =====================================================================

    @Override
    public SubscriptionResponse renewSubscription(Long id) {

        Subscription subscription = findOrThrow(id);

        if (subscription.getStatus() == SubscriptionStatus.CANCELLED) {
            throw new IllegalStateException("Cancelled subscription " + id + " cannot be renewed");
        }

        renewCycle(subscription, "RENEWED");

        return convertToResponse(subscriptionRepository.save(subscription));
    }

    @Override
    public void updateExpiredSubscriptions() {

        // Custom @Query: ACTIVE, no auto-renew, end date before today
        List<Subscription> dueSubscriptions =
                subscriptionRepository.findDueForExpiry(SubscriptionStatus.ACTIVE, LocalDate.now());

        for (Subscription subscription : dueSubscriptions) {

            subscription.setStatus(SubscriptionStatus.EXPIRED);
            subscription.addHistory("EXPIRED", "End date " + subscription.getEndDate() + " passed");

            subscriptionRepository.save(subscription);
        }
    }

    // v3 feature: the scheduler charges every auto-renew subscription that reached its renewal date
    @Override
    public int processAutoRenewals() {

        List<Subscription> due =
                subscriptionRepository.findDueForAutoRenewal(SubscriptionStatus.ACTIVE, LocalDate.now());

        int renewed = 0;

        for (Subscription subscription : due) {

            if (renewCycle(subscription, "AUTO_RENEWED")) {
                renewed++;
            }

            subscriptionRepository.save(subscription);
        }

        if (!due.isEmpty()) {
            System.out.println("Auto-renewal: " + renewed + " of " + due.size() + " subscriptions renewed");
        }

        return renewed;
    }

    @Override
    public SubscriptionResponse setAutoRenew(Long id, boolean enabled) {

        Subscription subscription = findOrThrow(id);

        if (enabled && subscription.getStatus() == SubscriptionStatus.CANCELLED) {
            throw new IllegalStateException("Cannot enable auto-renew on cancelled subscription " + id);
        }

        subscription.setAutoRenew(enabled);
        subscription.addHistory(enabled ? "AUTO_RENEW_ON" : "AUTO_RENEW_OFF",
                "Auto-renew " + (enabled ? "enabled" : "disabled"));

        return convertToResponse(subscriptionRepository.save(subscription));
    }

    // =====================================================================
    // v3 feature: revenue analytics
    // =====================================================================

    @Override
    @Transactional(readOnly = true)
    public List<SubscriptionResponse> getUpcomingRenewals(int days) {

        if (days < 1 || days > 365) {
            throw new IllegalArgumentException("days must be between 1 and 365");
        }

        LocalDate today = LocalDate.now();

        return subscriptionRepository
                .findByStatusAndEndDateBetweenOrderByEndDateAsc(SubscriptionStatus.ACTIVE, today, today.plusDays(days))
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public RevenueAnalyticsResponse getRevenueAnalytics() {

        List<Subscription> all = subscriptionRepository.findAll();
        List<Subscription> active = all.stream()
                .filter(s -> s.getStatus() == SubscriptionStatus.ACTIVE)
                .toList();

        BigDecimal mrr = active.stream()
                .map(this::monthlyAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        long activeUsers = active.stream().map(Subscription::getUserId).distinct().count();
        BigDecimal arpu = activeUsers == 0
                ? BigDecimal.ZERO.setScale(2)
                : mrr.divide(BigDecimal.valueOf(activeUsers), 2, RoundingMode.HALF_UP);

        long cancelled = countStatus(all, SubscriptionStatus.CANCELLED);
        long expired = countStatus(all, SubscriptionStatus.EXPIRED);
        double churn = all.isEmpty() ? 0.0 : round2((cancelled + expired) * 100.0 / all.size());

        Map<String, RevenueAnalyticsResponse.PlanStats> plans = new TreeMap<>();
        for (Subscription s : active) {
            RevenueAnalyticsResponse.PlanStats stats = plans.computeIfAbsent(
                    s.getPlanName(), p -> new RevenueAnalyticsResponse.PlanStats(0, BigDecimal.ZERO));
            stats.setActiveCount(stats.getActiveCount() + 1);
            stats.setMrr(stats.getMrr().add(monthlyAmount(s)));
        }

        return RevenueAnalyticsResponse.builder()
                .mrr(mrr)
                .arr(mrr.multiply(BigDecimal.valueOf(12)).setScale(2, RoundingMode.HALF_UP))
                .arpu(arpu)
                .totalSubscriptions(all.size())
                .activeSubscriptions(active.size())
                .cancelledSubscriptions(cancelled)
                .expiredSubscriptions(expired)
                .paymentFailedSubscriptions(countStatus(all, SubscriptionStatus.PAYMENT_FAILED))
                .autoRenewEnabled(active.stream().filter(Subscription::isAutoRenewEnabled).count())
                .churnRatePercent(churn)
                .planBreakdown(plans)
                .upcomingRenewals(getUpcomingRenewals(7))
                .collectedRevenue(fetchCollectedRevenue())
                .build();
    }

    // =====================================================================
    // Upcoming deduction notices
    // =====================================================================

    @Override
    @Transactional(readOnly = true)
    public List<UpcomingDeductionResponse> getUpcomingDeductions(Long userId, int days) {

        int window = days < 1 ? 3 : days;
        LocalDate today = LocalDate.now();

        return subscriptionRepository
                .findByUserIdAndStatusAndAutoRenewTrueAndEndDateBetweenOrderByEndDateAsc(
                        userId, SubscriptionStatus.ACTIVE, today, today.plusDays(window))
                .stream()
                .map(s -> new UpcomingDeductionResponse(
                        s.getSubscriptionId(),
                        s.getUserId(),
                        s.getPlanName(),
                        s.getEndDate(),
                        monthlyAmount(s),
                        currencyOf(s),
                        s.getStatus(),
                        s.isAutoRenewEnabled(),
                        "Upcoming automatic deduction of " + monthlyAmount(s) + " " + currencyOf(s)
                                + " on " + s.getEndDate() + " for plan " + s.getPlanName()
                                + ". Turn off autopay to stop this charge."))
                .toList();
    }

    // =====================================================================
    // Helpers
    // =====================================================================

    // Charge one billing cycle; on success move the dates forward one month
    private boolean renewCycle(Subscription subscription, String action) {

        if (charge(subscription, PaymentMode.SUCCESS)) {

            LocalDate base = subscription.getEndDate().isAfter(LocalDate.now())
                    ? subscription.getEndDate()
                    : LocalDate.now();

            subscription.setStartDate(base.plusDays(1));
            subscription.setEndDate(base.plusDays(1).plusMonths(1));
            subscription.setStatus(SubscriptionStatus.ACTIVE);
            subscription.setRenewalCount(subscription.getRenewalCountOrZero() + 1);
            subscription.addHistory(action, "Renewed until " + subscription.getEndDate()
                    + ", paid " + monthlyAmount(subscription) + " " + currencyOf(subscription));
            return true;
        }

        subscription.setStatus(SubscriptionStatus.PAYMENT_FAILED);
        subscription.addHistory("PAYMENT_FAILED", action + " payment failed");
        return false;
    }

    private boolean charge(Subscription subscription, PaymentMode mode) {

        PaymentRequestDto paymentRequest = PaymentRequestDto.builder()
                .userId(subscription.getUserId())
                .subscriptionId(subscription.getSubscriptionId())
                .amount(monthlyAmount(subscription))
                .currency(currencyOf(subscription))
                .paymentMode(mode)
                .build();

        PaymentResponseDto response = paymentClient.processPayment(paymentRequest);

        return response != null && "SUCCESS".equalsIgnoreCase(response.getStatus());
    }

    private Map<String, Object> fetchCollectedRevenue() {
        try {
            return paymentClient.getRevenueSummary();
        } catch (Exception e) {
            return Map.of("available", false, "message", "Payment-Service unavailable");
        }
    }

    private void verifyUserExists(Long userId) {
        if (userClient.getUserById(userId) == null) {
            throw new ResourceNotFoundException(
                    "User not found or User-Service unavailable, id: " + userId);
        }
    }

    private Subscription findOrThrow(Long id) {
        return subscriptionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found with id: " + id));
    }

    private BigDecimal monthlyAmount(Subscription subscription) {
        return subscription.getAmount() != null
                ? subscription.getAmount()
                : PlanCatalog.monthlyPrice(subscription.getPlanName());
    }

    private String currencyOf(Subscription subscription) {
        return hasText(subscription.getCurrency()) ? subscription.getCurrency() : DEFAULT_CURRENCY;
    }

    private static long countStatus(List<Subscription> list, SubscriptionStatus status) {
        return list.stream().filter(s -> s.getStatus() == status).count();
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private SubscriptionResponse convertToResponse(Subscription subscription) {

        return SubscriptionResponse.builder()
                .subscriptionId(subscription.getSubscriptionId())
                .userId(subscription.getUserId())
                .planName(subscription.getPlanName())
                .startDate(subscription.getStartDate())
                .endDate(subscription.getEndDate())
                .status(subscription.getStatus())
                .amount(monthlyAmount(subscription))
                .currency(currencyOf(subscription))
                .autoRenew(subscription.isAutoRenewEnabled())
                .renewalCount(subscription.getRenewalCountOrZero())
                .build();
    }

    private SubscriptionHistoryResponse convertToHistoryResponse(SubscriptionHistory history) {

        return new SubscriptionHistoryResponse(
                history.getHistoryId(),
                history.getSubscription().getSubscriptionId(),
                history.getAction(),
                history.getStatus(),
                history.getNote(),
                history.getCreatedAt()
        );
    }
}
