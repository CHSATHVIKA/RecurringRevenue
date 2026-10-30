package com.klef.sdp.client;

import com.klef.sdp.configuration.FeignConfig;
import com.klef.sdp.dto.UserResponse;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

// SubscriptionService -> UserService (found through Eureka by name)
@FeignClient(
        name = "User-Service",
        configuration = FeignConfig.class,
        fallback = UserClientFallback.class
)
public interface UserClient {

    @GetMapping("/user/get/{id}")
    UserResponse getUserById(
            @PathVariable("id") Long id
    );
}
