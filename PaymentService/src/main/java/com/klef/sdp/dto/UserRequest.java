package com.klef.sdp.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UserRequest {

	private Long userId;
	private String email;
	private String status;
}
