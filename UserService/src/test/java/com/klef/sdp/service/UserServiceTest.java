package com.klef.sdp.service;

import com.klef.sdp.client.SubscriptionClient;
import com.klef.sdp.dto.UserRequest;
import com.klef.sdp.entity.User;
import com.klef.sdp.exceptions.ResourceNotFoundException;
import com.klef.sdp.exceptions.UnauthorizedException;
import com.klef.sdp.repository.UserRepository;
import com.klef.sdp.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class UserServiceTest {

	// Fake database
	UserRepository userRepository = mock(UserRepository.class);

	BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
	JwtUtil jwtUtil = new JwtUtil("mysecretkeymysecretkeymysecretkeymysecretkey123", 86400000);

	UserServiceImpl userService = new UserServiceImpl(
			userRepository, passwordEncoder, jwtUtil, mock(SubscriptionClient.class));

	// Sample user saved in the "database"
	User user = new User(1L, "Sathvika", "sathvika@gmail.com",
			passwordEncoder.encode("pass123"), "9876543210");

	UserRequest newUser = new UserRequest("Sathvika", "sathvika@gmail.com", "pass123", "9876543210");

	// ✅ 1. Register with a new email works
	@Test
	void registerSuccess() {
		when(userRepository.findByEmail("sathvika@gmail.com")).thenReturn(Optional.empty());
		when(userRepository.save(any(User.class))).thenReturn(user);

		assertEquals("sathvika@gmail.com", userService.registerUser(newUser).getEmail());
	}

	// ❌ 2. Register with an email that already exists fails
	@Test
	void registerDuplicateEmail() {
		when(userRepository.findByEmail("sathvika@gmail.com")).thenReturn(Optional.of(user));

		assertThrows(IllegalArgumentException.class, () -> userService.registerUser(newUser));
	}

	// ✅ 3. Login with correct email + password gives a valid JWT token
	@Test
	void loginSuccess() {
		when(userRepository.findByEmail("sathvika@gmail.com")).thenReturn(Optional.of(user));

		String token = userService.login("sathvika@gmail.com", "pass123");

		assertTrue(jwtUtil.validateToken(token));
	}

	// ❌ 4. Login with wrong password fails
	@Test
	void loginWrongPassword() {
		when(userRepository.findByEmail("sathvika@gmail.com")).thenReturn(Optional.of(user));

		assertThrows(UnauthorizedException.class, () -> userService.login("sathvika@gmail.com", "wrong"));
	}

	// ❌ 5. Login with an email that is not registered fails
	@Test
	void loginWrongEmail() {
		when(userRepository.findByEmail("nobody@gmail.com")).thenReturn(Optional.empty());

		assertThrows(UnauthorizedException.class, () -> userService.login("nobody@gmail.com", "pass123"));
	}

	// ✅ 6. Get user by id when the user exists
	@Test
	void getUserFound() {
		when(userRepository.findById(1L)).thenReturn(Optional.of(user));

		assertEquals("Sathvika", userService.getUserById(1L).getName());
	}

	// ❌ 7. Get user by id when the user does not exist
	@Test
	void getUserNotFound() {
		when(userRepository.findById(99L)).thenReturn(Optional.empty());

		assertThrows(ResourceNotFoundException.class, () -> userService.getUserById(99L));
	}
}
