package com.klef.sdp.dto;

import com.klef.sdp.entity.SubscriptionStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionResponse {

    private Long subscriptionId;

    private Long userId;

    private String planName;

    private LocalDate startDate;

    private LocalDate endDate;

    private SubscriptionStatus status;

    private boolean autoPay;
}