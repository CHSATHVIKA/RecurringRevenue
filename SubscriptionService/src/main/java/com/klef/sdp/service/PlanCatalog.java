package com.klef.sdp.service;

import java.math.BigDecimal;
import java.util.Map;

// Single place for plan prices (used by create, renew, auto-renew and analytics)
public final class PlanCatalog {

    public static final BigDecimal DEFAULT_PRICE = new BigDecimal("19.99");

    private static final Map<String, BigDecimal> MONTHLY_PRICES = Map.of(
            "BASIC", new BigDecimal("9.99"),
            "STANDARD", new BigDecimal("19.99"),
            "PREMIUM", new BigDecimal("49.99"),
            "PRO", new BigDecimal("49.99"),
            "ENTERPRISE", new BigDecimal("99.99")
    );

    private PlanCatalog() {
    }

    public static BigDecimal monthlyPrice(String planName) {

        if (planName == null) {
            return DEFAULT_PRICE;
        }

        return MONTHLY_PRICES.getOrDefault(planName.trim().toUpperCase(), DEFAULT_PRICE);
    }

    public static String normalize(String planName) {
        return planName == null ? null : planName.trim().toUpperCase();
    }
}
