package com.klef.sdp.security;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

	private final JwtService jwtService;

	public JwtAuthenticationFilter(JwtService jwtService) {
		this.jwtService = jwtService;
	}

	@Override
	protected void doFilterInternal(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {

		String header = request.getHeader(HttpHeaders.AUTHORIZATION);
		if (header != null && !header.isBlank()) {
			String token = header.trim();
			while (token.regionMatches(true, 0, "Bearer ", 0, 7)) {
				token = token.substring(7).trim();
			}

			if (!token.isEmpty()) {
				try {
					if (jwtService.isTokenValid(token)
							&& SecurityContextHolder.getContext().getAuthentication() == null) {
						String username = jwtService.extractUsername(token);
						String role = jwtService.extractRole(token);
						// Role from the JWT (issued by UserService) becomes the authority
						UsernamePasswordAuthenticationToken authentication =
								new UsernamePasswordAuthenticationToken(
										username,
										null,
										List.of(new SimpleGrantedAuthority("ROLE_" + role)));
						SecurityContextHolder.getContext().setAuthentication(authentication);
					}
				} catch (JwtException | IllegalArgumentException ignored) {
					SecurityContextHolder.clearContext();
				}
			}
		}
		filterChain.doFilter(request, response);
	}
}
