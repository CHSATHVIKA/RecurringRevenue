package com.klef.sdp.service;

import com.klef.sdp.client.PaymentClient;
import com.klef.sdp.client.UserClient;
import com.klef.sdp.dto.*;
import com.klef.sdp.entity.Subscription;
import com.klef.sdp.entity.SubscriptionStatus;
import com.klef.sdp.exception.ResourceNotFoundException;
import com.klef.sdp.repository.SubscriptionRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
public class SubscriptionServiceImpl implements SubscriptionService {

    private final SubscriptionRepository subscriptionRepository;
    private final UserClient userClient;
    private final PaymentClient paymentClient;

    public SubscriptionServiceImpl(
            SubscriptionRepository subscriptionRepository,
            UserClient userClient,
            PaymentClient paymentClient) {

        this.subscriptionRepository = subscriptionRepository;
        this.userClient = userClient;
        this.paymentClient = paymentClient;
    }

    @Override
    public SubscriptionResponse createSubscription(
            SubscriptionRequest request) {

        // 1. Verify that the user exists in UserService
        UserResponse user = userClient.getUserById(request.getUserId());

        if (user == null) {
            throw new ResourceNotFoundException(
                    "User not found or User-Service unavailable, id: " + request.getUserId());
        }

        // 2. Create initial subscription in PENDING_PAYMENT state
        Subscription subscription = new Subscription();
        subscription.setUserId(request.getUserId());
        subscription.setPlanName(request.getPlanName());
        subscription.setStartDate(request.getStartDate() != null ? request.getStartDate() : LocalDate.now());
        subscription.setEndDate(request.getEndDate() != null ? request.getEndDate() : subscription.getStartDate().plusMonths(1));
        subscription.setStatus(SubscriptionStatus.PENDING_PAYMENT);

        Subscription saved = subscriptionRepository.save(subscription);

        // 3. Coordinate initial payment authorization with PaymentService
        BigDecimal amount = request.getAmount() != null ? request.getAmount() : determinePlanPrice(request.getPlanName());
        String currency = (request.getCurrency() != null && !request.getCurrency().isBlank()) ? request.getCurrency().toUpperCase() : "USD";
        PaymentMode mode = request.getPaymentMode() != null ? request.getPaymentMode() : PaymentMode.SUCCESS;

        PaymentRequestDto paymentRequest = PaymentRequestDto.builder()
                .userId(saved.getUserId())
                .subscriptionId(saved.getSubscriptionId())
                .amount(amount)
                .currency(currency)
                .paymentMode(mode)
                .build();

        // If PaymentService is down, the circuit breaker fallback returns status FAILED
        PaymentResponseDto paymentResponse = paymentClient.processPayment(paymentRequest);

        if ("SUCCESS".equalsIgnoreCase(paymentResponse.getStatus())) {
            saved.setStatus(SubscriptionStatus.ACTIVE);
        } else {
            saved.setStatus(SubscriptionStatus.PAYMENT_FAILED);
        }

        Subscription finalSaved = subscriptionRepository.save(saved);
        return convertToResponse(finalSaved);
    }

    @Override
    public SubscriptionResponse getSubscriptionById(Long id) {

        Subscription subscription =
                subscriptionRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Subscription not found with id: " + id));

        return convertToResponse(subscription);
    }

    @Override
    public List<SubscriptionResponse> getAllSubscriptions() {

        return subscriptionRepository.findAll()
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    @Override
    public List<SubscriptionResponse> getSubscriptionsByUserId(
            Long userId) {

        return subscriptionRepository.findByUserId(userId)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    @Override
    public SubscriptionResponse updateSubscription(
            Long id,
            SubscriptionRequest request) {

        Subscription subscription =
                subscriptionRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Subscription not found with id: " + id));

        // Verify that the updated user exists in UserService
        if (userClient.getUserById(request.getUserId()) == null) {
            throw new ResourceNotFoundException(
                    "User not found or User-Service unavailable, id: " + request.getUserId());
        }

        subscription.setUserId(request.getUserId());
        subscription.setPlanName(request.getPlanName());
        if (request.getStartDate() != null) {
            subscription.setStartDate(request.getStartDate());
        }
        if (request.getEndDate() != null) {
            subscription.setEndDate(request.getEndDate());
        }

        Subscription updated =
                subscriptionRepository.save(subscription);

        return convertToResponse(updated);
    }

    @Override
    public void cancelSubscription(Long id) {

        Subscription subscription =
                subscriptionRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Subscription not found with id: " + id));

        subscription.setStatus(SubscriptionStatus.CANCELLED);

        subscriptionRepository.save(subscription);
    }

    @Override
    public void updateExpiredSubscriptions() {

        List<Subscription> activeSubscriptions =
                subscriptionRepository.findByStatus(
                        SubscriptionStatus.ACTIVE);

        LocalDate today = LocalDate.now();

        for (Subscription subscription : activeSubscriptions) {

            if (subscription.getEndDate().isBefore(today)) {

                subscription.setStatus(
                        SubscriptionStatus.EXPIRED);

                subscriptionRepository.save(subscription);
            }
        }
    }

    @Override
    public SubscriptionResponse renewSubscription(Long id) {

        Subscription subscription =
                subscriptionRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Subscription not found with id: " + id));

        // Coordinate renewal payment with PaymentService
        BigDecimal amount = determinePlanPrice(subscription.getPlanName());
        PaymentRequestDto paymentRequest = PaymentRequestDto.builder()
                .userId(subscription.getUserId())
                .subscriptionId(subscription.getSubscriptionId())
                .amount(amount)
                .currency("USD")
                .paymentMode(PaymentMode.SUCCESS)
                .build();

        PaymentResponseDto paymentResponse = paymentClient.processPayment(paymentRequest);

        if ("SUCCESS".equalsIgnoreCase(paymentResponse.getStatus())) {
            LocalDate baseDate = subscription.getEndDate().isAfter(LocalDate.now())
                    ? subscription.getEndDate()
                    : LocalDate.now();

            LocalDate newStartDate = baseDate.plusDays(1);
            LocalDate newEndDate = newStartDate.plusMonths(1);

            subscription.setStartDate(newStartDate);
            subscription.setEndDate(newEndDate);
            subscription.setStatus(SubscriptionStatus.ACTIVE);
        } else {
            subscription.setStatus(SubscriptionStatus.PAYMENT_FAILED);
        }

        Subscription renewed =
                subscriptionRepository.save(subscription);

        return convertToResponse(renewed);
    }

    private BigDecimal determinePlanPrice(String planName) {
        if (planName == null) {
            return BigDecimal.valueOf(19.99);
        }
        return switch (planName.trim().toUpperCase()) {
            case "BASIC" -> BigDecimal.valueOf(9.99);
            case "STANDARD" -> BigDecimal.valueOf(19.99);
            case "PREMIUM", "PRO" -> BigDecimal.valueOf(49.99);
            case "ENTERPRISE" -> BigDecimal.valueOf(99.99);
            default -> BigDecimal.valueOf(19.99);
        };
    }

    private SubscriptionResponse convertToResponse(
            Subscription subscription) {

        return new SubscriptionResponse(
                subscription.getSubscriptionId(),
                subscription.getUserId(),
                subscription.getPlanName(),
                subscription.getStartDate(),
                subscription.getEndDate(),
                subscription.getStatus()
        );
    }
}