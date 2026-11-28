package com.klef.sdp.repository;

import com.klef.sdp.entity.Subscription;
import com.klef.sdp.entity.SubscriptionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface SubscriptionRepository
        extends JpaRepository<Subscription, Long> {

    List<Subscription> findByUserId(Long userId);

    List<Subscription> findByStatus(SubscriptionStatus status);

    List<Subscription> findByUserIdAndStatusAndAutoPayTrueAndEndDateBetween(
            Long userId,
            SubscriptionStatus status,
            LocalDate from,
            LocalDate to);
}