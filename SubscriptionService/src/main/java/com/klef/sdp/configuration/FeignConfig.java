package com.klef.sdp.configuration;

import com.klef.sdp.security.JwtUtil;
import feign.RequestInterceptor;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Configuration
public class FeignConfig {

    // 1. During a user request: forward the user's JWT to the other service
    // 2. No user request (scheduler / auto-renewal): send a short-lived system token
    @Bean
    public RequestInterceptor bearerTokenRequestInterceptor(JwtUtil jwtUtil) {

        return requestTemplate -> {

            String authorization = currentAuthorizationHeader();

            if (authorization == null) {
                authorization = "Bearer " + jwtUtil.generateSystemToken();
            }

            requestTemplate.header("Authorization", authorization);
        };
    }

    private String currentAuthorizationHeader() {

        ServletRequestAttributes attributes =
                (ServletRequestAttributes)
                        RequestContextHolder.getRequestAttributes();

        if (attributes == null) {
            return null;
        }

        HttpServletRequest request = attributes.getRequest();
        String authorization = request.getHeader("Authorization");

        return (authorization == null || authorization.isBlank()) ? null : authorization;
    }
}
