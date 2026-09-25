package com.klef.sdp.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class UserRequest {

	@JsonProperty("id")
	private Long userId;
	private String name;
	private String email;
	private String contact;
	private String status;
}
