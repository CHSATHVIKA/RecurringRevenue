package com.klef.sdp.controller;

import com.klef.sdp.dto.PaymentRequest;
import com.klef.sdp.dto.PaymentResponse;
import com.klef.sdp.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

	private final PaymentService paymentService;

	public PaymentController(PaymentService paymentService) {
		this.paymentService = paymentService;
	}

	@PreAuthorize("hasAnyRole('ADMIN','MANAGER','USER')")
	@PostMapping("/pay")
	public ResponseEntity<PaymentResponse> processPayment(@Valid @RequestBody PaymentRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(paymentService.processPayment(request));
	}

	@PreAuthorize("hasAnyRole('ADMIN','MANAGER','USER')")
	@GetMapping("/get/{paymentId}")
	public ResponseEntity<PaymentResponse> getPaymentById(@PathVariable Long paymentId) {
		return ResponseEntity.ok(paymentService.getPaymentById(paymentId));
	}

	@PreAuthorize("hasAnyRole('ADMIN','MANAGER','USER')")
	@GetMapping("/subscription/{subscriptionId}")
	public ResponseEntity<List<PaymentResponse>> getPaymentsBySubscriptionId(@PathVariable Long subscriptionId) {
		return ResponseEntity.ok(paymentService.getPaymentsBySubscriptionId(subscriptionId));
	}

	@PreAuthorize("hasAnyRole('ADMIN','MANAGER','USER')")
	@GetMapping("/user/{userId}")
	public ResponseEntity<List<PaymentResponse>> getPaymentsByUserId(@PathVariable Long userId) {
		return ResponseEntity.ok(paymentService.getPaymentsByUserId(userId));
	}

	// Only ADMIN / MANAGER can see all payments
	@PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
	@GetMapping("/all")
	public ResponseEntity<List<PaymentResponse>> getAllPayments() {
		return ResponseEntity.ok(paymentService.getAllPayments());
	}

	// Payments filtered by SUCCESS / FAILED
	@PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
	@GetMapping("/status/{status}")
	public ResponseEntity<List<PaymentResponse>> getPaymentsByStatus(@PathVariable String status) {
		return ResponseEntity.ok(paymentService.getPaymentsByStatus(status));
	}

	// Recurring revenue dashboard numbers
	@PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
	@GetMapping("/revenue")
	public ResponseEntity<Map<String, Object>> getRevenueSummary() {
		return ResponseEntity.ok(paymentService.getRevenueSummary());
	}

	// Only ADMIN can delete a payment record
	@PreAuthorize("hasRole('ADMIN')")
	@DeleteMapping("/delete/{paymentId}")
	public ResponseEntity<String> deletePayment(@PathVariable Long paymentId) {
		paymentService.deletePayment(paymentId);
		return ResponseEntity.ok("Payment deleted successfully");
	}
}
