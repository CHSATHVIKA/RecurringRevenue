package com.klef.sdp.client;

import com.klef.sdp.dto.UserResponse;
import org.springframework.stereotype.Component;

// Circuit breaker fallback: runs when UserService is down or the user is not found
@Component
public class UserClientFallback implements UserClient {

    @Override
    public UserResponse getUserById(Long id) {

        System.out.println("Fallback: User-Service is unavailable or user not found");

        return null;
    }
}
