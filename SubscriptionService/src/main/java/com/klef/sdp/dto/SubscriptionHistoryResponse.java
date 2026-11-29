package com.klef.sdp.dto;

import com.klef.sdp.entity.SubscriptionStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionHistoryResponse {

    private Long historyId;

    private Long subscriptionId;

    private String action;

    private SubscriptionStatus status;

    private String note;

    private LocalDateTime createdAt;
}
