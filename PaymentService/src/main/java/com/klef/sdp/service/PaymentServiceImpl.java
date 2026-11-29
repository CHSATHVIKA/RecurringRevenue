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
import com.klef.sdp.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class PaymentServiceImpl implements PaymentService {

	static final String SUBSCRIPTION_SKIPPED =
			"Subscription check skipped because Subscription-Service is not available";
	static final String USER_SKIPPED =
			"User check skipped because User-Service is not available";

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

	// noRollbackFor: a forced failure must still keep the FAILED payment row
	@Override
	@Transactional(noRollbackFor = PaymentProcessingException.class)
	public PaymentResponse processPayment(PaymentRequest request) {
		boolean forcedFailure = request.getPaymentMode() == PaymentMode.FORCE_FAILURE;

		Payment payment = Payment.builder()
				.userId(request.getUserId())
				.subscriptionId(request.getSubscriptionId())
				.amount(request.getAmount())
				.currency(request.getCurrency().toUpperCase())
				.status(forcedFailure ? "FAILED" : "SUCCESS")
				.transactionReference("TXN-" + UUID.randomUUID())
				.paymentDate(LocalDateTime.now())
				.build();

		Payment saved = paymentRepository.save(payment);

		String subscriptionNote = null;
		String userNote = null;
		if (!forcedFailure) {
			subscriptionNote = lookupSubscription(saved.getSubscriptionId());
			userNote = lookupUser(saved.getUserId());
		}

		PaymentResponse response = toResponse(saved, subscriptionNote, userNote);

		if (forcedFailure) {
			throw new PaymentProcessingException(
					"Payment was forced to fail. Reference " + saved.getTransactionReference(),
					response);
		}
		return response;
	}

	@Override
	@Transactional(readOnly = true)
	public PaymentResponse getPaymentById(Long paymentId) {
		Payment payment = paymentRepository.findById(paymentId)
				.orElseThrow(() -> new PaymentNotFoundException("Payment not found with id: " + paymentId));
		return toResponse(payment, null, null);
	}

	@Override
	@Transactional(readOnly = true)
	public List<PaymentResponse> getPaymentsByUserId(Long userId) {
		return paymentRepository.findByUserId(userId).stream()
				.map(payment -> toResponse(payment, null, null))
				.toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<PaymentResponse> getPaymentsBySubscriptionId(Long subscriptionId) {
		return paymentRepository.findBySubscriptionId(subscriptionId).stream()
				.map(payment -> toResponse(payment, null, null))
				.toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<PaymentResponse> getAllPayments() {
		return paymentRepository.findAll().stream()
				.map(payment -> toResponse(payment, null, null))
				.toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<PaymentResponse> getPaymentsByStatus(String status) {
		return paymentRepository.findByStatus(normalizeStatus(status)).stream()
				.map(payment -> toResponse(payment, null, null))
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

	// Recurring revenue summary built from the custom @Query methods
	@Override
	@Transactional(readOnly = true)
	public Map<String, Object> getRevenueSummary() {
		BigDecimal collected = paymentRepository.sumAmountByStatus("SUCCESS");
		BigDecimal failed = paymentRepository.sumAmountByStatus("FAILED");

		Map<String, Object> summary = new LinkedHashMap<>();
		summary.put("totalCollected", collected);
		summary.put("successfulPayments", paymentRepository.countByStatus("SUCCESS"));
		summary.put("failedAmount", failed);
		summary.put("failedPayments", paymentRepository.countByStatus("FAILED"));
		return summary;
	}

	@Override
	public void deletePayment(Long paymentId) {
		Payment payment = paymentRepository.findById(paymentId)
				.orElseThrow(() -> new PaymentNotFoundException("Payment not found with id: " + paymentId));
		paymentRepository.delete(payment);
	}

	private String lookupSubscription(Long subscriptionId) {
		try {
			SubscriptionRequest view = subscriptionClient.getSubscription(subscriptionId);
			if (view == null || view.getSubscriptionId() == null) {
				return SUBSCRIPTION_SKIPPED;
			}
			return "Subscription " + view.getSubscriptionId() + " confirmed with status "
					+ (view.getStatus() == null ? "UNKNOWN" : view.getStatus());
		} catch (Exception ex) {
			return SUBSCRIPTION_SKIPPED;
		}
	}

	private String lookupUser(Long userId) {
		try {
			UserRequest user = userClient.getUser(userId);
			if (user == null || user.getUserId() == null) {
				return USER_SKIPPED;
			}
			String detail = user.getEmail() != null ? user.getEmail()
					: (user.getStatus() == null ? "UNKNOWN" : user.getStatus());
			return "User " + user.getUserId() + " confirmed (" + detail + ")";
		} catch (Exception ex) {
			return USER_SKIPPED;
		}
	}

	private PaymentResponse toResponse(Payment payment, String subscriptionNote, String userNote) {
		return PaymentResponse.builder()
				.paymentId(payment.getPaymentId())
				.userId(payment.getUserId())
				.subscriptionId(payment.getSubscriptionId())
				.amount(payment.getAmount())
				.currency(payment.getCurrency())
				.status(payment.getStatus())
				.transactionReference(payment.getTransactionReference())
				.paymentDate(payment.getPaymentDate())
				.subscriptionNote(subscriptionNote)
				.userNote(userNote)
				.build();
	}
}
