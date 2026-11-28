package com.klef.sdp.service;

import com.klef.sdp.dto.SubscriptionRequest;
import com.klef.sdp.dto.SubscriptionResponse;
import com.klef.sdp.dto.UpcomingDeductionResponse;

import java.util.List;

public interface SubscriptionService {

    SubscriptionResponse createSubscription(SubscriptionRequest request);

    SubscriptionResponse getSubscriptionById(Long id);

    List<SubscriptionResponse> getAllSubscriptions();

    List<SubscriptionResponse> getSubscriptionsByUserId(Long userId);

    SubscriptionResponse updateSubscription(Long id, SubscriptionRequest request);

    void cancelSubscription(Long id);

    void updateExpiredSubscriptions();

    SubscriptionResponse renewSubscription(Long id);

    SubscriptionResponse setAutoPay(Long id, boolean enabled);

    List<UpcomingDeductionResponse> getUpcomingDeductions(Long userId, int days);
}