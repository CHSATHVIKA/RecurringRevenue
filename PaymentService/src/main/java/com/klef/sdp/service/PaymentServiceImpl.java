package com.klef.sdp.service;

import com.klef.sdp.client.SubscriptionClient;
import com.klef.sdp.client.UserClient;
import com.klef.sdp.dto.PaymentMode;
import com.klef.sdp.dto.PaymentRequest;
import com.klef.sdp.dto.PaymentResponse;
import com.klef.sdp.dto.SubscriptionRequest;
import com.klef.sdp.dto.UserRequest;
import com.klef.sdp.entity.Payment;
import com.klef.sdp.exception.PaymentNotFoundException;
import com.klef.sdp.exception.PaymentProcessingException;
import com.klef.sdp.exception.ResourceValidationException;
import com.klef.sdp.repository.PaymentRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class PaymentServiceImpl implements PaymentService {

	private final PaymentRepository paymentRepository;
	private final SubscriptionClient subscriptionClient;
	private final UserClient userClient;

	public PaymentServiceImpl(
			PaymentRepository paymentRepository,
			SubscriptionClient subscriptionClient,
			UserClient userClient) {
		this.paymentRepository = paymentRepository;
		this.subscriptionClient = subscriptionClient;
		this.userClient = userClient;
	}

	@Override
	public PaymentResponse processPayment(PaymentRequest request) {
		requireUserExists(request.getUserId());
		requireSubscriptionExists(request.getSubscriptionId());

		boolean forcedFailure = request.getPaymentMode() == PaymentMode.FORCE_FAILURE;
		String paymentStatus = forcedFailure ? "FAILED" : "SUCCESS";

		Payment payment = Payment.builder()
				.userId(request.getUserId())
				.subscriptionId(request.getSubscriptionId())
				.amount(request.getAmount())
				.currency(request.getCurrency().toUpperCase())
				.status(paymentStatus)
				.transactionReference("TXN-" + UUID.randomUUID())
				.paymentDate(LocalDateTime.now())
				.build();

		Payment saved = paymentRepository.save(payment);

		// Use existing Subscription cancel API only on failure (no Subscription code changes needed)
		if (forcedFailure) {
			cancelSubscription(saved.getSubscriptionId());
		}

		PaymentResponse response = toResponse(saved);

		if (forcedFailure) {
			throw new PaymentProcessingException(
					"Payment was forced to fail. Reference " + saved.getTransactionReference(),
					response);
		}
		return response;
	}

	@Override
	public PaymentResponse getPaymentById(Long paymentId) {
		Payment payment = paymentRepository.findById(paymentId)
				.orElseThrow(() -> new PaymentNotFoundException("Payment not found with id: " + paymentId));
		return toResponse(payment);
	}

	@Override
	public List<PaymentResponse> getAllPayments() {
		return paymentRepository.findAll().stream()
				.map(this::toResponse)
				.toList();
	}

	@Override
	public List<PaymentResponse> getPaymentsByUserId(Long userId) {
		return paymentRepository.findByUserId(userId).stream()
				.map(this::toResponse)
				.toList();
	}

	@Override
	public List<PaymentResponse> getPaymentsBySubscriptionId(Long subscriptionId) {
		return paymentRepository.findBySubscriptionId(subscriptionId).stream()
				.map(this::toResponse)
				.toList();
	}

	@Override
	public List<PaymentResponse> getPaymentsByStatus(String status) {
		String normalized = normalizeStatus(status);
		return paymentRepository.findByStatus(normalized).stream()
				.map(this::toResponse)
				.toList();
	}

	private String normalizeStatus(String status) {
		if (status == null || status.isBlank()) {
			throw new IllegalArgumentException("Payment status is required");
		}
		String normalized = status.trim().toUpperCase();
		if (!"SUCCESS".equals(normalized) && !"FAILED".equals(normalized)) {
			throw new IllegalArgumentException(
					"Payment status must be SUCCESS or FAILED, got: " + status);
		}
		return normalized;
	}

	private void requireUserExists(Long userId) {
		try {
			UserRequest user = userClient.getUser(userId);
			if (user == null || user.getUserId() == null) {
				throw new ResourceValidationException("User not found with id: " + userId);
			}
		} catch (ResourceValidationException ex) {
			throw ex;
		} catch (Exception ex) {
			throw new ResourceValidationException(
					"User not found or User-Service unavailable for id: " + userId);
		}
	}

	private void requireSubscriptionExists(Long subscriptionId) {
		try {
			SubscriptionRequest subscription = subscriptionClient.getSubscription(subscriptionId);
			if (subscription == null || subscription.getSubscriptionId() == null) {
				throw new ResourceValidationException("Subscription not found with id: " + subscriptionId);
			}
		} catch (ResourceValidationException ex) {
			throw ex;
		} catch (Exception ex) {
			throw new ResourceValidationException(
					"Subscription not found or Subscription-Service unavailable for id: " + subscriptionId);
		}
	}

	private void cancelSubscription(Long subscriptionId) {
		try {
			subscriptionClient.cancelSubscription(subscriptionId);
		} catch (Exception ex) {
			throw new ResourceValidationException(
					"Could not cancel subscription " + subscriptionId
							+ ". Subscription-Service may be unavailable.");
		}
	}

	private PaymentResponse toResponse(Payment payment) {
		return PaymentResponse.builder()
				.paymentId(payment.getPaymentId())
				.userId(payment.getUserId())
				.subscriptionId(payment.getSubscriptionId())
				.amount(payment.getAmount())
				.currency(payment.getCurrency())
				.status(payment.getStatus())
				.transactionReference(payment.getTransactionReference())
				.paymentDate(payment.getPaymentDate())
				.build();
	}
}
