package com.klef.sdp.security;

import org.springframework.stereotype.Service;

/**
 * JWT service used by the security filter.
 * Does not create tokens. It only validates tokens issued by User Service.
 */
@Service
public class JwtService {

	private final JwtUtil jwtUtil;

	public JwtService(JwtUtil jwtUtil) {
		this.jwtUtil = jwtUtil;
	}

	public String extractUsername(String token) {
		return jwtUtil.extractUsername(token);
	}

	public String extractRole(String token) {
		return jwtUtil.extractRole(token);
	}

	public boolean isTokenValid(String token) {
		return jwtUtil.isTokenValid(token);
	}
}
