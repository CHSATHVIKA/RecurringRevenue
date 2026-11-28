package com.klef.sdp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.klef.sdp.client.SubscriptionClient;
import com.klef.sdp.client.UserClient;
import com.klef.sdp.dto.SubscriptionRequest;
import com.klef.sdp.dto.UserRequest;
import com.klef.sdp.repository.PaymentRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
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

	@Autowired
	private PaymentRepository paymentRepository;

	@Value("${app.jwt.secret}")
	private String jwtSecret;

	@MockitoBean
	private SubscriptionClient subscriptionClient;

	@MockitoBean
	private UserClient userClient;

	@BeforeEach
	void cleanPayments() {
		paymentRepository.deleteAll();
	}

	@Test
	void contextLoads() {
	}

	@Test
	void successModeCreatesPaymentAndCanBeReadBack() throws Exception {
		stubExistingUser(5L);
		stubExistingSubscription(10L, "ACTIVE");

		String token = testToken("testuser");

		MvcResult created = mockMvc.perform(post("/api/payments")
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
				.andExpect(jsonPath("$.subscriptionNote").doesNotExist())
				.andExpect(jsonPath("$.userNote").doesNotExist())
				.andReturn();

		verify(userClient).getUser(5L);
		verify(subscriptionClient).getSubscription(10L);
		verify(subscriptionClient, never()).cancelSubscription(anyLong());

		Number paymentId = objectMapper.readTree(created.getResponse().getContentAsString()).get("paymentId").numberValue();

		mockMvc.perform(get("/api/payments/" + paymentId).header("Authorization", "Bearer " + token))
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
	void forceFailureIsSavedCancelsSubscriptionAndReturns400() throws Exception {
		stubExistingUser(8L);
		stubExistingSubscription(20L, "ACTIVE");
		when(subscriptionClient.cancelSubscription(eq(20L))).thenReturn("Subscription cancelled successfully");
		String token = testToken("testuser");

		mockMvc.perform(post("/api/payments")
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

		verify(subscriptionClient).cancelSubscription(20L);

		mockMvc.perform(get("/api/payments/user/8").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].status").value("FAILED"));
	}

	@Test
	void rejectsWhenUserDoesNotExist() throws Exception {
		when(userClient.getUser(anyLong())).thenThrow(new RuntimeException("not found"));
		String token = testToken("testuser");

		mockMvc.perform(post("/api/payments")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "userId": 999,
								  "subscriptionId": 10,
								  "amount": 5.00,
								  "currency": "INR",
								  "paymentMode": "SUCCESS"
								}
								"""))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value(
						"User not found or User-Service unavailable for id: 999"));
	}

	@Test
	void rejectsWhenSubscriptionDoesNotExist() throws Exception {
		stubExistingUser(5L);
		when(subscriptionClient.getSubscription(anyLong())).thenThrow(new RuntimeException("not found"));
		String token = testToken("testuser");

		mockMvc.perform(post("/api/payments")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "userId": 5,
								  "subscriptionId": 999,
								  "amount": 5.00,
								  "currency": "INR",
								  "paymentMode": "SUCCESS"
								}
								"""))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value(
						"Subscription not found or Subscription-Service unavailable for id: 999"));
	}

	@Test
	void missingTokenIsRejected() throws Exception {
		mockMvc.perform(post("/api/payments")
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
		mockMvc.perform(get("/api/payments/99999").header("Authorization", "Bearer " + token))
				.andExpect(status().isNotFound());
	}

	@Test
	void listAllAndGetPaymentsByStatus() throws Exception {
		stubExistingUser(5L);
		stubExistingSubscription(10L, "ACTIVE");
		stubExistingUser(8L);
		stubExistingSubscription(20L, "ACTIVE");
		when(subscriptionClient.cancelSubscription(eq(20L))).thenReturn("Subscription cancelled successfully");
		String token = testToken("testuser");

		mockMvc.perform(post("/api/payments")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "userId": 5,
								  "subscriptionId": 10,
								  "amount": 19.99,
								  "currency": "USD",
								  "paymentMode": "SUCCESS"
								}
								"""))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/api/payments")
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
				.andExpect(status().isBadRequest());

		mockMvc.perform(get("/api/payments").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2));

		mockMvc.perform(get("/api/payments/status/SUCCESS").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].status").value("SUCCESS"));

		mockMvc.perform(get("/api/payments/status/failed").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].status").value("FAILED"));
	}

	@Test
	void invalidStatusReturns400() throws Exception {
		String token = testToken("testuser");
		mockMvc.perform(get("/api/payments/status/PENDING").header("Authorization", "Bearer " + token))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value(
						"Payment status must be SUCCESS or FAILED, got: PENDING"));
	}

	@Test
	void validationFailureReturns400() throws Exception {
		String token = testToken("testuser");
		mockMvc.perform(post("/api/payments")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "userId": -1,
								  "subscriptionId": 10,
								  "amount": 0,
								  "currency": "US",
								  "paymentMode": "SUCCESS"
								}
								"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("Validation failed"))
				.andExpect(jsonPath("$.fieldErrors").exists());
	}

	private void stubExistingUser(Long userId) {
		UserRequest user = new UserRequest();
		user.setUserId(userId);
		user.setName("Demo User");
		user.setEmail("demo@example.com");
		when(userClient.getUser(userId)).thenReturn(user);
	}

	private void stubExistingSubscription(Long subscriptionId, String status) {
		when(subscriptionClient.getSubscription(subscriptionId))
				.thenReturn(subscription(subscriptionId, status));
	}

	private SubscriptionRequest subscription(Long id, String status) {
		SubscriptionRequest view = new SubscriptionRequest();
		view.setSubscriptionId(id);
		view.setStatus(status);
		view.setAutoPay(true);
		return view;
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
