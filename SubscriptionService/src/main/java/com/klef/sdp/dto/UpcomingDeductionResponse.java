package com.klef.sdp.dto;

import com.klef.sdp.entity.SubscriptionStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

// Advance notice to the user before an automatic deduction
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpcomingDeductionResponse {

    private Long subscriptionId;
    private Long userId;
    private String planName;
    private LocalDate nextDeductionDate;
    private BigDecimal amount;
    private String currency;
    private SubscriptionStatus status;
    private boolean autoPay;
    private String message;
}
