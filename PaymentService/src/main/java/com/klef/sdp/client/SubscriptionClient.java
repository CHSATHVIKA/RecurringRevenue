package com.klef.sdp.client;

import com.klef.sdp.configuration.FeignConfig;
import com.klef.sdp.dto.SubscriptionRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;

@FeignClient(
		name = "Subscription-Service",
		url = "${subscription.service.url:http://localhost:8002}",
		configuration = FeignConfig.class
)
public interface SubscriptionClient {

	@GetMapping("/subscription/{subscriptionId}")
	SubscriptionRequest getSubscription(@PathVariable("subscriptionId") Long subscriptionId);

	@PutMapping("/subscription/{subscriptionId}/payment-outcome/{outcome}")
	SubscriptionRequest applyPaymentOutcome(
			@PathVariable("subscriptionId") Long subscriptionId,
			@PathVariable("outcome") String outcome);
}
