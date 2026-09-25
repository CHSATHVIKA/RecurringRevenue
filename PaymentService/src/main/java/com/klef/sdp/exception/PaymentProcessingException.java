package com.klef.sdp.exception;

import com.klef.sdp.dto.PaymentResponse;

public class PaymentProcessingException extends RuntimeException {

	private final PaymentResponse payment;

	public PaymentProcessingException(String message, PaymentResponse payment) {
		super(message);
		this.payment = payment;
	}

	public PaymentResponse getPayment() {
		return payment;
	}
}
