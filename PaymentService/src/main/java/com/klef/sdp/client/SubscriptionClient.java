package com.klef.sdp.client;

import com.klef.sdp.configuration.FeignConfig;
import com.klef.sdp.dto.SubscriptionRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(
		name = "Subscription-Service",
		url = "${subscription.service.url:http://localhost:8002}",
		configuration = FeignConfig.class
)
public interface SubscriptionClient {

	@GetMapping("/subscription/{subscriptionId}")
	SubscriptionRequest getSubscription(@PathVariable("subscriptionId") Long subscriptionId);
}
