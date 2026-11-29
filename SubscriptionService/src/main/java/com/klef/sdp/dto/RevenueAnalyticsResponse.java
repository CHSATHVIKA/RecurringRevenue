package com.klef.sdp.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

// v3 feature: recurring revenue KPIs for the business dashboard
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RevenueAnalyticsResponse {

    // Monthly Recurring Revenue = sum of the monthly price of every ACTIVE subscription
    private BigDecimal mrr;

    // Annual Recurring Revenue = MRR x 12
    private BigDecimal arr;

    // Average Revenue Per User = MRR / distinct active users
    private BigDecimal arpu;

    private long totalSubscriptions;

    private long activeSubscriptions;

    private long cancelledSubscriptions;

    private long expiredSubscriptions;

    private long paymentFailedSubscriptions;

    private long autoRenewEnabled;

    // (cancelled + expired) / total x 100
    private double churnRatePercent;

    // plan -> { count, mrr }
    private Map<String, PlanStats> planBreakdown;

    // ACTIVE subscriptions renewing in the next 7 days
    private List<SubscriptionResponse> upcomingRenewals;

    // Real money collected, read from PaymentService through Feign
    private Map<String, Object> collectedRevenue;

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class PlanStats {
        private long activeCount;
        private BigDecimal mrr;
    }
}
