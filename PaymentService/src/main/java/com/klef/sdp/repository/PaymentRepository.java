package com.klef.sdp.repository;

import com.klef.sdp.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

	List<Payment> findByUserId(Long userId);

	List<Payment> findBySubscriptionId(Long subscriptionId);

	List<Payment> findByStatus(String status);
}
