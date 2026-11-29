package com.klef.sdp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.klef.sdp.client.SubscriptionClient;
import com.klef.sdp.client.UserClient;
import com.klef.sdp.dto.SubscriptionRequest;
import com.klef.sdp.dto.UserRequest;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class PaymentServiceApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Value("${app.jwt.secret}")
	private String jwtSecret;

	@MockitoBean
	private SubscriptionClient subscriptionClient;

	@MockitoBean
	private UserClient userClient;

	@Test
	void contextLoads() {
	}

	@Test
	void successModeCreatesPaymentAndCanBeReadBack() throws Exception {
		SubscriptionRequest view = new SubscriptionRequest();
		view.setSubscriptionId(10L);
		view.setUserId(5L);
		view.setStatus("ACTIVE");
		when(subscriptionClient.getSubscription(10L)).thenReturn(view);

		UserRequest user = new UserRequest();
		user.setUserId(5L);
		user.setEmail("demo@example.com");
		user.setStatus("ACTIVE");
		when(userClient.getUser(5L)).thenReturn(user);

		String token = testToken("testuser");

		MvcResult created = mockMvc.perform(post("/api/payments/pay")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "userId": 5,
								  "subscriptionId": 10,
								  "amount": 19.99,
								  "currency": "usd",
								  "paymentMode": "SUCCESS"
								}
								"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("SUCCESS"))
				.andExpect(jsonPath("$.currency").value("USD"))
				.andExpect(jsonPath("$.transactionReference").exists())
				.andExpect(jsonPath("$.subscriptionNote").value("Subscription 10 confirmed with status ACTIVE"))
				.andExpect(jsonPath("$.userNote").value("User 5 confirmed (demo@example.com)"))
				.andReturn();

		Number paymentId = objectMapper.readTree(created.getResponse().getContentAsString()).get("paymentId").numberValue();

		mockMvc.perform(get("/api/payments/get/" + paymentId).header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.paymentId").value(paymentId))
				.andExpect(jsonPath("$.status").value("SUCCESS"));

		mockMvc.perform(get("/api/payments/user/5").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].userId").value(5));

		mockMvc.perform(get("/api/payments/subscription/10").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].subscriptionId").value(10));
	}

	@Test
	void forceFailureIsSavedAndReturns400() throws Exception {
		when(subscriptionClient.getSubscription(anyLong())).thenThrow(new RuntimeException("down"));
		when(userClient.getUser(anyLong())).thenThrow(new RuntimeException("down"));
		String token = testToken("testuser");

		mockMvc.perform(post("/api/payments/pay")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "userId": 8,
								  "subscriptionId": 20,
								  "amount": 5.00,
								  "currency": "INR",
								  "paymentMode": "FORCE_FAILURE"
								}
								"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").exists())
				.andExpect(jsonPath("$.payment.status").value("FAILED"))
				.andExpect(jsonPath("$.payment.transactionReference").exists());

		mockMvc.perform(get("/api/payments/user/8").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].status").value("FAILED"));
	}

	@Test
	void missingTokenIsRejected() throws Exception {
		mockMvc.perform(post("/api/payments/pay")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "userId": 1,
								  "subscriptionId": 1,
								  "amount": 1.00,
								  "currency": "USD",
								  "paymentMode": "SUCCESS"
								}
								"""))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void unknownPaymentReturns404() throws Exception {
		String token = testToken("testuser");
		mockMvc.perform(get("/api/payments/get/99999").header("Authorization", "Bearer " + token))
				.andExpect(status().isNotFound());
	}

	@Test
	void revenueAndAdminEndpointsUseRoles() throws Exception {
		when(subscriptionClient.getSubscription(anyLong())).thenThrow(new RuntimeException("down"));
		when(userClient.getUser(anyLong())).thenThrow(new RuntimeException("down"));
		String admin = roleToken("ADMIN");
		String user = testToken("testuser");

		String created = mockMvc.perform(post("/api/payments/pay")
						.header("Authorization", "Bearer " + user)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "userId": 30, "subscriptionId": 40, "amount": 99.99, "currency": "USD", "paymentMode": "SUCCESS" }
								"""))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		Number paymentId = objectMapper.readTree(created).get("paymentId").numberValue();

		// USER cannot see revenue / all payments / delete
		mockMvc.perform(get("/api/payments/revenue").header("Authorization", "Bearer " + user))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/payments/all").header("Authorization", "Bearer " + user))
				.andExpect(status().isForbidden());
		mockMvc.perform(delete("/api/payments/delete/" + paymentId).header("Authorization", "Bearer " + user))
				.andExpect(status().isForbidden());

		// ADMIN can
		mockMvc.perform(get("/api/payments/revenue").header("Authorization", "Bearer " + admin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalCollected").isNumber())
				.andExpect(jsonPath("$.successfulPayments").isNumber());
		mockMvc.perform(get("/api/payments/all").header("Authorization", "Bearer " + admin))
				.andExpect(status().isOk());
		mockMvc.perform(delete("/api/payments/delete/" + paymentId).header("Authorization", "Bearer " + admin))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/payments/get/" + paymentId).header("Authorization", "Bearer " + admin))
				.andExpect(status().isNotFound());
	}

	@Test
	void invalidPaymentReturnsFieldErrors() throws Exception {
		mockMvc.perform(post("/api/payments/pay")
						.header("Authorization", "Bearer " + testToken("testuser"))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "userId": -1, "amount": 0, "currency": "RUPEES" }
								"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors.userId").exists())
				.andExpect(jsonPath("$.fieldErrors.subscriptionId").exists())
				.andExpect(jsonPath("$.fieldErrors.currency").exists());
	}

	private String roleToken(String role) {
		SecretKey key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
		Date now = new Date();
		return Jwts.builder()
				.subject(role.toLowerCase() + "@gmail.com")
				.claim("role", role)
				.issuedAt(now)
				.expiration(new Date(now.getTime() + 3_600_000))
				.signWith(key)
				.compact();
	}

	private String testToken(String username) {
		SecretKey key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
		Date now = new Date();
		return Jwts.builder()
				.subject(username)
				.issuedAt(now)
				.expiration(new Date(now.getTime() + 3_600_000))
				.signWith(key)
				.compact();
	}
}
