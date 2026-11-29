package com.klef.sdp.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Component
public class JwtUtil {

    // Identity used when the scheduler calls other services (no user request in progress)
    public static final String SYSTEM_SUBJECT = "subscription-service@system";

    private static final long SYSTEM_TOKEN_VALIDITY_MS = 5 * 60 * 1000;

    private final SecretKey secretKey;

    public JwtUtil(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.expiration}") long expiration) {

        this.secretKey = Keys.hmacShaKeyFor(
                secret.getBytes(StandardCharsets.UTF_8)
        );
    }

    public String extractEmail(String token) {
        return getClaims(token).getSubject();
    }

    // Role claim from the token, USER if the token has none
    public String extractRole(String token) {
        Object role = getClaims(token).get("role");
        return role == null ? "USER" : role.toString();
    }

    // Short-lived service token (role ADMIN) for scheduler -> Payment/User calls
    public String generateSystemToken() {

        Date now = new Date();

        return Jwts.builder()
                .setSubject(SYSTEM_SUBJECT)
                .claim("role", "ADMIN")
                .setIssuedAt(now)
                .setExpiration(new Date(now.getTime() + SYSTEM_TOKEN_VALIDITY_MS))
                .signWith(secretKey, SignatureAlgorithm.HS256)
                .compact();
    }

    public boolean validateToken(String token) {

        try {
            Claims claims = getClaims(token);

            return claims.getExpiration()
                    .after(new Date());

        } catch (io.jsonwebtoken.ExpiredJwtException e) {
            System.err.println("JWT Token Expired: " + e.getMessage());
            return false;
        } catch (io.jsonwebtoken.security.SignatureException | io.jsonwebtoken.MalformedJwtException e) {
            System.err.println("JWT Token Invalid/Malformed: " + e.getMessage());
            return false;
        } catch (Exception e) {
            System.err.println("JWT Validation Error: " + e.getMessage());
            return false;
        }
    }

    private Claims getClaims(String token) {

        return Jwts.parserBuilder()
                .setSigningKey(secretKey)
                .build()
                .parseClaimsJws(token)
                .getBody();
    }
}
