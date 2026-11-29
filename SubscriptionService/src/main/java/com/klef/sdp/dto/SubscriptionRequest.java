package com.klef.sdp.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionRequest {

    @NotNull(message = "userId is required")
    @Positive(message = "userId must be positive")
    private Long userId;

    @NotBlank(message = "planName is required")
    @Pattern(regexp = "(?i)BASIC|STANDARD|PREMIUM|PRO|ENTERPRISE",
            message = "planName must be BASIC, STANDARD, PREMIUM, PRO or ENTERPRISE")
    private String planName;

    // Optional: defaults to today
    private LocalDate startDate;

    // Optional: defaults to startDate + 1 month
    private LocalDate endDate;

    // Optional: defaults to the plan price
    @DecimalMin(value = "0.01", message = "amount must be greater than 0")
    private BigDecimal amount;

    // Optional: defaults to USD
    @Pattern(regexp = "^[A-Za-z]{3}$", message = "currency must be a 3-letter code like INR or USD")
    private String currency;

    // Optional: SUCCESS (default) or FORCE_FAILURE
    private PaymentMode paymentMode;

    // Optional: auto-renewal on the renewal date (default true)
    private Boolean autoRenew;

    public SubscriptionRequest(Long userId, String planName, LocalDate startDate, LocalDate endDate) {
        this.userId = userId;
        this.planName = planName;
        this.startDate = startDate;
        this.endDate = endDate;
    }

    @JsonIgnore
    @AssertTrue(message = "endDate must be after startDate")
    public boolean isDateRangeValid() {
        return startDate == null || endDate == null || endDate.isAfter(startDate);
    }
}
