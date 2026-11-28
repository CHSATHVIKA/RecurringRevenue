package com.klef.sdp.controller;

import com.klef.sdp.dto.SubscriptionRequest;
import com.klef.sdp.dto.SubscriptionResponse;
import com.klef.sdp.dto.UpcomingDeductionResponse;
import com.klef.sdp.service.SubscriptionService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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

    @PostMapping
    public ResponseEntity<SubscriptionResponse> createSubscription(
            @RequestBody SubscriptionRequest request) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(subscriptionService.createSubscription(request));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SubscriptionResponse> getSubscription(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                subscriptionService.getSubscriptionById(id));
    }

    @GetMapping("/all")
    public ResponseEntity<List<SubscriptionResponse>> getAllSubscriptions() {

        return ResponseEntity.ok(
                subscriptionService.getAllSubscriptions());
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<SubscriptionResponse>> getByUserId(
            @PathVariable Long userId) {

        return ResponseEntity.ok(
                subscriptionService.getSubscriptionsByUserId(userId));
    }

    /**
     * Advance notice of automatic deductions for ACTIVE subscriptions
     * with autopay ON whose endDate (next charge day) is within {days}.
     */
    @GetMapping("/upcoming-deductions/{userId}")
    public ResponseEntity<List<UpcomingDeductionResponse>> getUpcomingDeductions(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "3") int days) {

        return ResponseEntity.ok(
                subscriptionService.getUpcomingDeductions(userId, days));
    }

    @PutMapping("/{id}")
    public ResponseEntity<SubscriptionResponse> updateSubscription(
            @PathVariable Long id,
            @RequestBody SubscriptionRequest request) {

        return ResponseEntity.ok(
                subscriptionService.updateSubscription(id, request));
    }

    @PutMapping("/{id}/cancel")
    public ResponseEntity<String> cancelSubscription(
            @PathVariable Long id) {

        subscriptionService.cancelSubscription(id);

        return ResponseEntity.ok(
                "Subscription cancelled successfully");
    }

    @PutMapping("/{id}/renew")
    public ResponseEntity<SubscriptionResponse> renewSubscription(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                subscriptionService.renewSubscription(id));
    }

    @PutMapping("/{id}/autopay/on")
    public ResponseEntity<SubscriptionResponse> turnAutoPayOn(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                subscriptionService.setAutoPay(id, true));
    }

    @PutMapping("/{id}/autopay/off")
    public ResponseEntity<SubscriptionResponse> turnAutoPayOff(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                subscriptionService.setAutoPay(id, false));
    }
}