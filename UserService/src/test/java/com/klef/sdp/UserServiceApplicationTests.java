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

	// Role-based authorization: USER -> 403 on /user/all, ADMIN -> 200
	@Test
	void roleBasedAccessToAllUsers() throws Exception {

		mockMvc.perform(post("/user/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "name": "Admin", "email": "admin@gmail.com", "password": "admin123",
								  "contact": "9000000001", "role": "ADMIN" }
								"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.role").value("ADMIN"));

		mockMvc.perform(post("/user/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "name": "Normal", "email": "normal@gmail.com", "password": "normal123",
								  "contact": "9000000002" }
								"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.role").value("USER"));

		String adminToken = JsonPath.read(mockMvc.perform(post("/user/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"email\": \"admin@gmail.com\", \"password\": \"admin123\" }"))
				.andReturn().getResponse().getContentAsString(), "$.token");

		String userToken = JsonPath.read(mockMvc.perform(post("/user/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"email\": \"normal@gmail.com\", \"password\": \"normal123\" }"))
				.andReturn().getResponse().getContentAsString(), "$.token");

		mockMvc.perform(get("/user/all").header("Authorization", "Bearer " + userToken))
				.andExpect(status().isForbidden());

		mockMvc.perform(get("/user/all").header("Authorization", "Bearer " + adminToken))
				.andExpect(status().isOk());
	}

	// Validation: bad email / short password / bad contact -> 400
	@Test
	void invalidRegisterIsRejected() throws Exception {

		mockMvc.perform(post("/user/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "name": "X", "email": "not-an-email", "password": "1", "contact": "123" }
								"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.email").exists())
				.andExpect(jsonPath("$.password").exists())
				.andExpect(jsonPath("$.contact").exists());
	}

	@Test
	void invalidTokenIsRejected() throws Exception {

		mockMvc.perform(get("/user/all")
						.header("Authorization", "Bearer invalid.token.value"))
				.andExpect(status().isUnauthorized());
	}
}
