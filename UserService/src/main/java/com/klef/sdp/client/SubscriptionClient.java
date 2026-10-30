package com.klef.sdp.client;

import com.klef.sdp.configuration.FeignConfig;
import com.klef.sdp.dto.SubscriptionResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

// UserService -> SubscriptionService (found through Eureka by name)
@FeignClient(
        name = "Subscription-Service",
        configuration = FeignConfig.class,
        fallback = SubscriptionClientFallback.class
)
public interface SubscriptionClient {

    @GetMapping("/subscription/user/{userId}")
    List<SubscriptionResponse> getSubscriptionsByUserId(
            @PathVariable("userId") Long userId
    );
}
