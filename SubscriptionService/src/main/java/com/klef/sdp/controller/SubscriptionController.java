package com.klef.sdp.controller;

import com.klef.sdp.dto.RevenueAnalyticsResponse;
import com.klef.sdp.dto.SubscriptionHistoryResponse;
import com.klef.sdp.dto.SubscriptionRequest;
import com.klef.sdp.dto.SubscriptionResponse;
import com.klef.sdp.dto.UpcomingDeductionResponse;
import com.klef.sdp.service.SubscriptionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/subscription")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    public SubscriptionController(
            SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','USER')")
    @PostMapping("/add")
    public ResponseEntity<SubscriptionResponse> createSubscription(
            @Valid @RequestBody SubscriptionRequest request) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(subscriptionService.createSubscription(request));
    }

    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','USER')")
    @GetMapping("/get/{id}")
    public ResponseEntity<SubscriptionResponse> getSubscription(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                subscriptionService.getSubscriptionById(id));
    }

    // Only ADMIN / MANAGER can see every subscription
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    @GetMapping("/all")
    public ResponseEntity<List<SubscriptionResponse>> getAllSubscriptions() {

        return ResponseEntity.ok(
                subscriptionService.getAllSubscriptions());
    }

    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','USER')")
    @GetMapping("/user/{userId}")
    public ResponseEntity<List<SubscriptionResponse>> getByUserId(
            @PathVariable Long userId) {

        return ResponseEntity.ok(
                subscriptionService.getSubscriptionsByUserId(userId));
    }

    // Life-cycle history of one subscription (OneToMany relationship)
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','USER')")
    @GetMapping("/history/{id}")
    public ResponseEntity<List<SubscriptionHistoryResponse>> getHistory(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                subscriptionService.getSubscriptionHistory(id));
    }

    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    @PutMapping("/update/{id}")
    public ResponseEntity<SubscriptionResponse> updateSubscription(
            @PathVariable Long id,
            @Valid @RequestBody SubscriptionRequest request) {

        return ResponseEntity.ok(
                subscriptionService.updateSubscription(id, request));
    }

    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','USER')")
    @PutMapping("/cancel/{id}")
    public ResponseEntity<String> cancelSubscription(
            @PathVariable Long id) {

        subscriptionService.cancelSubscription(id);

        return ResponseEntity.ok(
                "Subscription cancelled successfully");
    }

    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','USER')")
    @PutMapping("/renew/{id}")
    public ResponseEntity<SubscriptionResponse> renewSubscription(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                subscriptionService.renewSubscription(id));
    }

    // ---------------- v3 feature: auto-renewal + revenue analytics ----------------

    // Turn automatic monthly billing on/off for one subscription
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','USER')")
    @PutMapping("/auto-renew/{id}")
    public ResponseEntity<SubscriptionResponse> setAutoRenew(
            @PathVariable Long id,
            @RequestParam boolean enabled) {

        return ResponseEntity.ok(
                subscriptionService.setAutoRenew(id, enabled));
    }

    // Autopay on/off (same flag as auto-renew)
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','USER')")
    @PutMapping("/{id}/autopay/on")
    public ResponseEntity<SubscriptionResponse> turnAutoPayOn(@PathVariable Long id) {
        return ResponseEntity.ok(subscriptionService.setAutoRenew(id, true));
    }

    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','USER')")
    @PutMapping("/{id}/autopay/off")
    public ResponseEntity<SubscriptionResponse> turnAutoPayOff(@PathVariable Long id) {
        return ResponseEntity.ok(subscriptionService.setAutoRenew(id, false));
    }

    // Notification: deductions coming up for a user in the next {days} days (default 3)
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','USER')")
    @GetMapping("/upcoming-deductions/{userId}")
    public ResponseEntity<List<UpcomingDeductionResponse>> getUpcomingDeductions(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "3") int days) {

        return ResponseEntity.ok(subscriptionService.getUpcomingDeductions(userId, days));
    }

    // Run the billing cycle now (same job the scheduler runs every minute)
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/billing/run")
    public ResponseEntity<java.util.Map<String, Object>> runBillingNow() {

        int renewed = subscriptionService.processAutoRenewals();
        subscriptionService.updateExpiredSubscriptions();

        return ResponseEntity.ok(java.util.Map.of(
                "autoRenewed", renewed,
                "message", "Billing cycle completed"));
    }

    // ACTIVE subscriptions renewing in the next N days
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    @GetMapping("/upcoming-renewals")
    public ResponseEntity<List<SubscriptionResponse>> getUpcomingRenewals(
            @RequestParam(defaultValue = "7") int days) {

        return ResponseEntity.ok(
                subscriptionService.getUpcomingRenewals(days));
    }

    // MRR, ARR, ARPU, churn, plan breakdown + collected revenue from PaymentService
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    @GetMapping("/analytics")
    public ResponseEntity<RevenueAnalyticsResponse> getRevenueAnalytics() {

        return ResponseEntity.ok(
                subscriptionService.getRevenueAnalytics());
    }

    // Only ADMIN can permanently delete a subscription (history is deleted by cascade)
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<String> deleteSubscription(
            @PathVariable Long id) {

        subscriptionService.deleteSubscription(id);

        return ResponseEntity.ok(
                "Subscription deleted successfully");
    }
}
