package com.klef.sdp.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class PaymentResponseDto {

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
