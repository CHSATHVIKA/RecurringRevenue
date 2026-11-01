package com.klef.sdp.controller;

import com.klef.sdp.dto.PaymentRequest;
import com.klef.sdp.dto.PaymentResponse;
import com.klef.sdp.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

	private final PaymentService paymentService;

	public PaymentController(PaymentService paymentService) {
		this.paymentService = paymentService;
	}

	@PostMapping
	public ResponseEntity<PaymentResponse> processPayment(@Valid @RequestBody PaymentRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(paymentService.processPayment(request));
	}

	@GetMapping
	public ResponseEntity<List<PaymentResponse>> getAllPayments() {
		return ResponseEntity.ok(paymentService.getAllPayments());
	}

	@GetMapping("/status/{status}")
	public ResponseEntity<List<PaymentResponse>> getPaymentsByStatus(@PathVariable String status) {
		return ResponseEntity.ok(paymentService.getPaymentsByStatus(status));
	}

	@GetMapping("/{paymentId}")
	public ResponseEntity<PaymentResponse> getPaymentById(@PathVariable Long paymentId) {
		return ResponseEntity.ok(paymentService.getPaymentById(paymentId));
	}

	@GetMapping("/subscription/{subscriptionId}")
	public ResponseEntity<List<PaymentResponse>> getPaymentsBySubscriptionId(@PathVariable Long subscriptionId) {
		return ResponseEntity.ok(paymentService.getPaymentsBySubscriptionId(subscriptionId));
	}

	@GetMapping("/user/{userId}")
	public ResponseEntity<List<PaymentResponse>> getPaymentsByUserId(@PathVariable Long userId) {
		return ResponseEntity.ok(paymentService.getPaymentsByUserId(userId));
	}
}
