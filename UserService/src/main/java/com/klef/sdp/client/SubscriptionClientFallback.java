package com.klef.sdp.client;

import com.klef.sdp.dto.SubscriptionResponse;
import org.springframework.stereotype.Component;

import java.util.List;

// Circuit breaker fallback: runs when SubscriptionService is down or fails
@Component
public class SubscriptionClientFallback implements SubscriptionClient {

    @Override
    public List<SubscriptionResponse> getSubscriptionsByUserId(Long userId) {

        System.out.println("Fallback: Subscription-Service is unavailable, returning empty list");

        return List.of();
    }
}
