package com.klef.sdp.controller;

import com.klef.sdp.dto.SubscriptionRequest;
import com.klef.sdp.dto.SubscriptionResponse;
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

    @PostMapping("/add")
    public ResponseEntity<SubscriptionResponse> createSubscription(
            @RequestBody SubscriptionRequest request) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(subscriptionService.createSubscription(request));
    }

    @GetMapping("/get/{id}")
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

    @PutMapping("/update/{id}")
    public ResponseEntity<SubscriptionResponse> updateSubscription(
            @PathVariable Long id,
            @RequestBody SubscriptionRequest request) {

        return ResponseEntity.ok(
                subscriptionService.updateSubscription(id, request));
    }

    @PutMapping("/cancel/{id}")
    public ResponseEntity<String> cancelSubscription(
            @PathVariable Long id) {

        subscriptionService.cancelSubscription(id);

        return ResponseEntity.ok(
                "Subscription cancelled successfully");
    }

    @PutMapping("/renew/{id}")
    public ResponseEntity<SubscriptionResponse> renewSubscription(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                subscriptionService.renewSubscription(id));
    }
}