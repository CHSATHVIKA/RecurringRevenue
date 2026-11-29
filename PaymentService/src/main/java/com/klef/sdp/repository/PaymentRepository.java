package com.klef.sdp.repository;

import com.klef.sdp.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;

import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

	List<Payment> findByUserId(Long userId);

	List<Payment> findBySubscriptionId(Long subscriptionId);

	List<Payment> findByStatus(String status);

	// Custom JPQL: total collected revenue for a status (SUCCESS = money actually received)
	@Query("SELECT COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.status = :status")
	BigDecimal sumAmountByStatus(@Param("status") String status);

	long countByStatus(String status);
}
