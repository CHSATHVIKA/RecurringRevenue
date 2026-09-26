package com.klef.sdp.client;

import com.klef.sdp.configuration.FeignConfig;
import com.klef.sdp.dto.UserRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(
		name = "User-Service",
		url = "${user.service.url:http://localhost:8001}",
		configuration = FeignConfig.class
)
public interface UserClient {

	@GetMapping("/user/{userId}")
	UserRequest getUser(@PathVariable("userId") Long userId);
}
