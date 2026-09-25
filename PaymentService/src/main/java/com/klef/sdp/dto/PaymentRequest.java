package com.klef.sdp.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class PaymentRequest {

	@NotNull(message = "userId is required")
	@Positive(message = "userId must be positive")
	private Long userId;

	@NotNull(message = "subscriptionId is required")
	@Positive(message = "subscriptionId must be positive")
	private Long subscriptionId;

	@NotNull(message = "amount is required")
	@DecimalMin(value = "0.01", message = "amount must be at least 0.01")
	private BigDecimal amount;

	@NotBlank(message = "currency is required")
	@Size(min = 3, max = 3, message = "currency must be a 3-letter code")
	private String currency;

	@NotNull(message = "paymentMode is required and must be SUCCESS or FORCE_FAILURE")
	private PaymentMode paymentMode;
}
