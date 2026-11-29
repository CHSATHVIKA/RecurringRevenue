package com.klef.sdp.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * Low-level JWT helper. Payment Service only validates tokens.
 * User Service is responsible for creating tokens with the same secret.
 */
@Component
public class JwtUtil {

	private final SecretKey key;

	public JwtUtil(@Value("${app.jwt.secret}") String secret) {
		this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
	}

	public String extractUsername(String token) {
		return parseClaims(token).getSubject();
	}

	// Role claim from the token, USER if the token has none
	public String extractRole(String token) {
		Object role = parseClaims(token).get("role");
		return role == null ? "USER" : role.toString();
	}

	public boolean isTokenValid(String token) {
		try {
			Claims claims = parseClaims(token);
			return claims.getExpiration() != null && claims.getExpiration().after(new Date());
		} catch (JwtException | IllegalArgumentException ex) {
			return false;
		}
	}

	private Claims parseClaims(String token) {
		return Jwts.parser()
				.verifyWith(key)
				.build()
				.parseSignedClaims(token)
				.getPayload();
	}
}
