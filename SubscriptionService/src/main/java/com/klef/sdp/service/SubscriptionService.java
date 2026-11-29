package com.klef.sdp.service;

import com.klef.sdp.dto.RevenueAnalyticsResponse;
import com.klef.sdp.dto.SubscriptionHistoryResponse;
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

    void deleteSubscription(Long id);

    List<SubscriptionHistoryResponse> getSubscriptionHistory(Long id);

    void updateExpiredSubscriptions();

    SubscriptionResponse renewSubscription(Long id);

    // ---------- v3 feature: auto-renewal billing + revenue analytics ----------

    SubscriptionResponse setAutoRenew(Long id, boolean enabled);

    int processAutoRenewals();

    List<SubscriptionResponse> getUpcomingRenewals(int days);

    RevenueAnalyticsResponse getRevenueAnalytics();

    // Notices before the next automatic deduction (autopay = auto-renew)
    List<UpcomingDeductionResponse> getUpcomingDeductions(Long userId, int days);
}
