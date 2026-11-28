package com.klef.sdp.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class SubscriptionRequest {

	private Long subscriptionId;
	private Long userId;
	private String planName;
	private String status;
	/** null or true = autopay allowed; false = block payment */
	private Boolean autoPay;
}
