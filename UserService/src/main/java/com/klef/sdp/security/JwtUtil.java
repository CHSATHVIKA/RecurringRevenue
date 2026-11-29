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

    private final SecretKey secretKey;

    private final long expiration;

    public JwtUtil(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.expiration}") long expiration) {

        this.secretKey = Keys.hmacShaKeyFor(
                secret.getBytes(StandardCharsets.UTF_8)
        );

        this.expiration = expiration;
    }

    public String generateToken(String email) {
        return generateToken(email, "USER");
    }

    // Token carries the email (subject) and the role claim used for authorization
    public String generateToken(String email, String role) {

        Date now = new Date();

        Date expiryDate = new Date(
                now.getTime() + expiration
        );

        return Jwts.builder()
                .setSubject(email)
                .claim("role", role)
                .setIssuedAt(now)
                .setExpiration(expiryDate)
                .signWith(secretKey, SignatureAlgorithm.HS256)
                .compact();
    }

    public String extractEmail(String token) {

        return getClaims(token).getSubject();
    }

    // Role claim from the token, USER if the token has none (old tokens)
    public String extractRole(String token) {

        Object role = getClaims(token).get("role");

        return role == null ? "USER" : role.toString();
    }

    public boolean validateToken(String token) {

        try {

            Claims claims = getClaims(token);

            return claims.getExpiration()
                    .after(new Date());

        } catch (io.jsonwebtoken.ExpiredJwtException e) {
            System.err.println("UserService JWT Token Expired: " + e.getMessage());
            return false;
        } catch (io.jsonwebtoken.security.SignatureException | io.jsonwebtoken.MalformedJwtException e) {
            System.err.println("UserService JWT Token Invalid/Malformed: " + e.getMessage());
            return false;
        } catch (Exception e) {
            System.err.println("UserService JWT Validation Error: " + e.getMessage());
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