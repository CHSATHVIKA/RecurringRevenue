package com.klef.sdp.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// Runs the billing cycle. fixedRate is 60 s for the demo (production: once a day with a cron).
@Component
public class SubscriptionScheduler {

    private final SubscriptionService subscriptionService;

    public SubscriptionScheduler(SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    @Scheduled(fixedRateString = "${subscription.scheduler.rate-ms:60000}")
    public void runBillingCycle() {

        // 1. Charge auto-renew subscriptions whose renewal date has come
        subscriptionService.processAutoRenewals();

        // 2. Expire subscriptions that ended and do not auto-renew
        subscriptionService.updateExpiredSubscriptions();
    }
}
