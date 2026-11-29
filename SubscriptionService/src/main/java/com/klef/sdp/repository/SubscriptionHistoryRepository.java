package com.klef.sdp.repository;

import com.klef.sdp.entity.SubscriptionHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SubscriptionHistoryRepository
        extends JpaRepository<SubscriptionHistory, Long> {

    // Derived query through the relationship: history.subscription.subscriptionId
    List<SubscriptionHistory> findBySubscriptionSubscriptionIdOrderByCreatedAtAsc(Long subscriptionId);
}
