package com.klef.sdp.client;

import com.klef.sdp.dto.PaymentRequestDto;
import com.klef.sdp.dto.PaymentResponseDto;
import org.springframework.stereotype.Component;

import java.util.Map;

// Circuit breaker fallback: runs when PaymentService is down or the payment fails
@Component
public class PaymentClientFallback implements PaymentClient {

    @Override
    public PaymentResponseDto processPayment(PaymentRequestDto request) {

        System.out.println("Fallback: Payment-Service is unavailable or payment failed");

        PaymentResponseDto response = new PaymentResponseDto();
        response.setSubscriptionId(request.getSubscriptionId());
        response.setStatus("FAILED");

        return response;
    }

    @Override
    public Map<String, Object> getRevenueSummary() {

        System.out.println("Fallback: Payment-Service is unavailable for revenue summary");

        return Map.of("available", false, "message", "Payment-Service unavailable");
    }
}
