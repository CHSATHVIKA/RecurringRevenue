package com.klef.sdp;

import com.jayway.jsonpath.JsonPath;
import com.klef.sdp.client.SubscriptionClient;
import com.klef.sdp.dto.SubscriptionResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Integration test: starts the full UserService (controller + service + security + database)
@SpringBootTest
@AutoConfigureMockMvc
class UserServiceApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	// SubscriptionService is not running during tests, so we mock the Feign client
	@MockitoBean
	private SubscriptionClient subscriptionClient;

	@Test
	void contextLoads() {
	}

	@Test
	void registerLoginAndGetUserWithJwt() throws Exception {

		// 1. Register a user
		String registerResponse = mockMvc.perform(post("/user/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "name": "Test User",
								  "email": "test@gmail.com",
								  "password": "test123",
								  "contact": "9999999999"
								}
								"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.email").value("test@gmail.com"))
				.andReturn().getResponse().getContentAsString();

		Integer userId = JsonPath.read(registerResponse, "$.id");

		// 2. Same email again should fail
		mockMvc.perform(post("/user/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "name": "Test User",
								  "email": "test@gmail.com",
								  "password": "test123",
								  "contact": "8888888888"
								}
								"""))
				.andExpect(status().isBadRequest());

		// 3. Login and get JWT token
		String loginResponse = mockMvc.perform(post("/user/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "email": "test@gmail.com",
								  "password": "test123"
								}
								"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.token").exists())
				.andReturn().getResponse().getContentAsString();

		String token = JsonPath.read(loginResponse, "$.token");

		// 4. Without token -> 401 Unauthorized
		mockMvc.perform(get("/user/get/" + userId))
				.andExpect(status().isUnauthorized());

		// 5. With token -> 200 OK
		mockMvc.perform(get("/user/get/" + userId)
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Test User"));

		// 6. UserService -> SubscriptionService call
		when(subscriptionClient.getSubscriptionsByUserId(anyLong()))
				.thenReturn(List.of(new SubscriptionResponse(
						1L, userId.longValue(), "BASIC",
						LocalDate.now(), LocalDate.now().plusMonths(1), "ACTIVE")));

		mockMvc.perform(get("/user/subscriptions/" + userId)
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].planName").value("BASIC"));
	}

	@Test
	void loginWithWrongPasswordFails() throws Exception {

		mockMvc.perform(post("/user/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "email": "nobody@gmail.com",
								  "password": "wrong"
								}
								"""))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void invalidTokenIsRejected() throws Exception {

		mockMvc.perform(get("/user/all")
						.header("Authorization", "Bearer invalid.token.value"))
				.andExpect(status().isUnauthorized());
	}
}
