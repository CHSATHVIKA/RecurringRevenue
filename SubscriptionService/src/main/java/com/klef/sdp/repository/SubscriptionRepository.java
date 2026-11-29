package com.klef.sdp.repository;

import com.klef.sdp.entity.Subscription;
import com.klef.sdp.entity.SubscriptionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface SubscriptionRepository
        extends JpaRepository<Subscription, Long> {

    List<Subscription> findByUserId(Long userId);

    List<Subscription> findByStatus(SubscriptionStatus status);

    long countByStatus(SubscriptionStatus status);

    // Scheduler: ACTIVE subscriptions without auto-renew whose end date has passed -> EXPIRED
    @Query("SELECT s FROM Subscription s WHERE s.status = :status AND s.endDate < :today "
            + "AND (s.autoRenew IS NULL OR s.autoRenew = false)")
    List<Subscription> findDueForExpiry(
            @Param("status") SubscriptionStatus status,
            @Param("today") LocalDate today);

    // Scheduler (v3): ACTIVE auto-renew subscriptions whose billing date has come -> charge again
    @Query("SELECT s FROM Subscription s WHERE s.status = :status AND s.autoRenew = true "
            + "AND s.endDate <= :today")
    List<Subscription> findDueForAutoRenewal(
            @Param("status") SubscriptionStatus status,
            @Param("today") LocalDate today);

    // Notices: one user's auto-renew subscriptions that will be charged soon
    List<Subscription> findByUserIdAndStatusAndAutoRenewTrueAndEndDateBetweenOrderByEndDateAsc(
            Long userId, SubscriptionStatus status, LocalDate from, LocalDate to);

    // Analytics (v3): subscriptions renewing between two dates
    List<Subscription> findByStatusAndEndDateBetweenOrderByEndDateAsc(
            SubscriptionStatus status, LocalDate from, LocalDate to);
}
