package com.klef.sdp.dto;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Builder
public class PaymentResponse {

	private Long paymentId;
	private Long userId;
	private Long subscriptionId;
	private BigDecimal amount;
	private String currency;
	private String status;
	private String transactionReference;
	private LocalDateTime paymentDate;
	private String subscriptionNote;
	private String userNote;
}
