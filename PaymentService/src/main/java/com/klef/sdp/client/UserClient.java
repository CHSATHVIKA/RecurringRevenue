package com.klef.sdp.client;

import com.klef.sdp.dto.UserRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "User-Service")
public interface UserClient {

	@GetMapping("/api/users/{userId}")
	UserRequest getUser(@PathVariable("userId") Long userId);
}
