package com.klef.sdp.client;

import com.klef.sdp.configuration.FeignConfig;
import com.klef.sdp.dto.UserResponse;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(
        name = "USER-SERVICE",
        url = "${user.service.url:http://localhost:8001}",
        configuration = FeignConfig.class
)
public interface UserClient {

    @GetMapping("/user/{id}")
    UserResponse getUserById(
            @PathVariable("id") Long id
    );
}