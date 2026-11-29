package com.klef.sdp.service;

import com.klef.sdp.dto.PaymentRequest;
import com.klef.sdp.dto.PaymentResponse;

import java.util.List;
import java.util.Map;

public interface PaymentService {

	PaymentResponse processPayment(PaymentRequest request);

	PaymentResponse getPaymentById(Long paymentId);

	List<PaymentResponse> getPaymentsByUserId(Long userId);

	List<PaymentResponse> getPaymentsBySubscriptionId(Long subscriptionId);

	List<PaymentResponse> getAllPayments();

	List<PaymentResponse> getPaymentsByStatus(String status);

	Map<String, Object> getRevenueSummary();

	void deletePayment(Long paymentId);
}
