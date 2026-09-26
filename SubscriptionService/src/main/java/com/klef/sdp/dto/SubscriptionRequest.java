package com.klef.sdp.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionRequest {

    private Long userId;

    private String planName;

    private LocalDate startDate;

    private LocalDate endDate;
}