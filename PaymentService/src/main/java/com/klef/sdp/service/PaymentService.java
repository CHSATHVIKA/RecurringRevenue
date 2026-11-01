package com.klef.sdp.service;

import com.klef.sdp.dto.PaymentRequest;
import com.klef.sdp.dto.PaymentResponse;

import java.util.List;

public interface PaymentService {

	PaymentResponse processPayment(PaymentRequest request);

	PaymentResponse getPaymentById(Long paymentId);

	List<PaymentResponse> getAllPayments();

	List<PaymentResponse> getPaymentsByUserId(Long userId);

	List<PaymentResponse> getPaymentsBySubscriptionId(Long subscriptionId);

	List<PaymentResponse> getPaymentsByStatus(String status);
}
