package com.klef.sdp.service;

import com.klef.sdp.client.SubscriptionClient;
import com.klef.sdp.client.UserClient;
import com.klef.sdp.dto.PaymentMode;
import com.klef.sdp.dto.PaymentRequest;
import com.klef.sdp.dto.PaymentResponse;
import com.klef.sdp.dto.SubscriptionRequest;
import com.klef.sdp.dto.UserRequest;
import com.klef.sdp.entity.Payment;
import com.klef.sdp.exception.PaymentNotFoundException;
import com.klef.sdp.repository.PaymentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceImplTest {

	@Mock
	private PaymentRepository paymentRepository;

	@Mock
	private SubscriptionClient subscriptionClient;

	@Mock
	private UserClient userClient;

	@InjectMocks
	private PaymentServiceImpl paymentService;

	@Test
	void successPaymentIsSaved() {
		UserRequest user = new UserRequest();
		user.setUserId(1L);
		when(userClient.getUser(1L)).thenReturn(user);

		SubscriptionRequest subscription = new SubscriptionRequest();
		subscription.setSubscriptionId(10L);
		when(subscriptionClient.getSubscription(10L)).thenReturn(subscription);

		when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> {
			Payment payment = invocation.getArgument(0);
			payment.setPaymentId(100L);
			return payment;
		});

		PaymentRequest request = new PaymentRequest();
		request.setUserId(1L);
		request.setSubscriptionId(10L);
		request.setAmount(new BigDecimal("19.99"));
		request.setCurrency("usd");
		request.setPaymentMode(PaymentMode.SUCCESS);

		PaymentResponse response = paymentService.processPayment(request);

		assertEquals(100L, response.getPaymentId());
		assertEquals("SUCCESS", response.getStatus());
		assertEquals("USD", response.getCurrency());
	}

	@Test
	void paymentsByStatusAreFilteredAndValidated() {
		when(paymentRepository.findByStatus("FAILED")).thenReturn(java.util.List.of());

		assertEquals(0, paymentService.getPaymentsByStatus("failed").size());
		assertThrows(IllegalArgumentException.class, () -> paymentService.getPaymentsByStatus("PENDING"));
	}

	@Test
	void getPaymentByIdThrowsWhenMissing() {
		when(paymentRepository.findById(99L)).thenReturn(Optional.empty());

		assertThrows(PaymentNotFoundException.class, () -> paymentService.getPaymentById(99L));
	}

	@Test
	void getPaymentByIdReturnsPayment() {
		Payment payment = Payment.builder()
				.paymentId(5L)
				.userId(1L)
				.subscriptionId(10L)
				.amount(new BigDecimal("9.99"))
				.currency("INR")
				.status("SUCCESS")
				.transactionReference("TXN-ABC")
				.paymentDate(LocalDateTime.now())
				.build();
		when(paymentRepository.findById(5L)).thenReturn(Optional.of(payment));

		PaymentResponse response = paymentService.getPaymentById(5L);

		assertEquals(5L, response.getPaymentId());
		assertEquals("SUCCESS", response.getStatus());
	}
}
