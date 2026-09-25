package com.klef.sdp.client;

import com.klef.sdp.dto.SubscriptionRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "Subscription-Service")
public interface SubscriptionClient {

	@GetMapping("/api/subscriptions/{subscriptionId}")
	SubscriptionRequest getSubscription(@PathVariable("subscriptionId") Long subscriptionId);
}
