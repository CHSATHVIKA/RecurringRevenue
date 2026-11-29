package com.klef.sdp.client;

import com.klef.sdp.configuration.FeignConfig;
import com.klef.sdp.dto.PaymentRequestDto;
import com.klef.sdp.dto.PaymentResponseDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;

// SubscriptionService -> PaymentService (found through Eureka by name)
@FeignClient(
        name = "Payment-Service",
        configuration = FeignConfig.class,
        fallback = PaymentClientFallback.class
)
public interface PaymentClient {

    @PostMapping("/api/payments/pay")
    PaymentResponseDto processPayment(@RequestBody PaymentRequestDto request);

    // v3: collected revenue for the analytics dashboard
    @GetMapping("/api/payments/revenue")
    Map<String, Object> getRevenueSummary();
}
