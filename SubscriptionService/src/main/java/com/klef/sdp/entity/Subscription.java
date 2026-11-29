package com.klef.sdp.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "subscriptions")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Subscription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "subscription_id")
    private Long subscriptionId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "plan_name", nullable = false)
    private String planName;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private SubscriptionStatus status;

    // Price charged every billing cycle (monthly). Null for rows created before v3 -> plan price is used.
    @Column(name = "amount", precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "currency", length = 3)
    private String currency;

    // v3 feature: when true the scheduler charges the user automatically on the renewal date
    @Column(name = "auto_renew")
    private Boolean autoRenew;

    // How many billing cycles were renewed (manual + automatic)
    @Column(name = "renewal_count")
    private Integer renewalCount;

    // One subscription -> many history records (created, renewed, cancelled, expired ...)
    // cascade + orphanRemoval: history is saved/deleted together with the subscription
    @OneToMany(mappedBy = "subscription", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private List<SubscriptionHistory> history = new ArrayList<>();

    // Keeps both sides of the relationship in sync
    public void addHistory(String action, String note) {

        SubscriptionHistory entry = new SubscriptionHistory();
        entry.setAction(action);
        entry.setStatus(this.status);
        entry.setNote(note);
        entry.setSubscription(this);

        history.add(entry);
    }

    public boolean isAutoRenewEnabled() {
        return Boolean.TRUE.equals(autoRenew);
    }

    public int getRenewalCountOrZero() {
        return renewalCount == null ? 0 : renewalCount;
    }
}
