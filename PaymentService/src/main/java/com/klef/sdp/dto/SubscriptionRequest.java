package com.klef.sdp.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SubscriptionRequest {

	private Long subscriptionId;
	private Long userId;
	private String status;
}
