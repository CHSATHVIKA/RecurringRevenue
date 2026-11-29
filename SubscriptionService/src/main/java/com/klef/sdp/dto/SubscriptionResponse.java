package com.klef.sdp.dto;

import com.klef.sdp.entity.SubscriptionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionResponse {

    private Long subscriptionId;

    private Long userId;

    private String planName;

    private LocalDate startDate;

    private LocalDate endDate;

    private SubscriptionStatus status;

    private BigDecimal amount;

    private String currency;

    private boolean autoRenew;

    private int renewalCount;
}
