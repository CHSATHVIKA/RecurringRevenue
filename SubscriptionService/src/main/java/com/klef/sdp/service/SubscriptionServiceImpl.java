package com.klef.sdp.service;

import com.klef.sdp.client.UserClient;

import com.klef.sdp.dto.SubscriptionRequest;
import com.klef.sdp.dto.SubscriptionResponse;
import com.klef.sdp.dto.UpcomingDeductionResponse;
import com.klef.sdp.entity.Subscription;
import com.klef.sdp.entity.SubscriptionStatus;
import com.klef.sdp.exception.ResourceNotFoundException;
import com.klef.sdp.repository.SubscriptionRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
public class SubscriptionServiceImpl implements SubscriptionService {

    private final SubscriptionRepository subscriptionRepository;
    private final UserClient userClient;

    public SubscriptionServiceImpl(
            SubscriptionRepository subscriptionRepository,
            UserClient userClient) {

        this.subscriptionRepository = subscriptionRepository;
        this.userClient = userClient;
    }

    @Override
    public SubscriptionResponse createSubscription(
            SubscriptionRequest request) {

        // Verify that the user exists in UserService
        userClient.getUserById(request.getUserId());

        Subscription subscription = new Subscription();

        subscription.setUserId(request.getUserId());
        subscription.setPlanName(request.getPlanName());
        subscription.setStartDate(request.getStartDate());
        subscription.setEndDate(request.getEndDate());
        subscription.setStatus(SubscriptionStatus.ACTIVE);
        subscription.setAutoPay(true);

        Subscription saved =
                subscriptionRepository.save(subscription);

        return convertToResponse(saved);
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
        userClient.getUserById(request.getUserId());

        subscription.setUserId(request.getUserId());
        subscription.setPlanName(request.getPlanName());
        subscription.setStartDate(request.getStartDate());
        subscription.setEndDate(request.getEndDate());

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

        LocalDate newStartDate =
                subscription.getEndDate().plusDays(1);

        LocalDate newEndDate =
                newStartDate.plusMonths(1);

        subscription.setStartDate(newStartDate);
        subscription.setEndDate(newEndDate);
        subscription.setStatus(SubscriptionStatus.ACTIVE);

        Subscription renewed =
                subscriptionRepository.save(subscription);

        return convertToResponse(renewed);
    }

    @Override
    public SubscriptionResponse setAutoPay(Long id, boolean enabled) {

        Subscription subscription =
                subscriptionRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Subscription not found with id: " + id));

        subscription.setAutoPay(enabled);
        Subscription saved = subscriptionRepository.save(subscription);
        return convertToResponse(saved);
    }

    @Override
    public List<UpcomingDeductionResponse> getUpcomingDeductions(Long userId, int days) {

        int window = days < 1 ? 3 : days;
        LocalDate today = LocalDate.now();
        LocalDate until = today.plusDays(window);

        return subscriptionRepository
                .findByUserIdAndStatusAndAutoPayTrueAndEndDateBetween(
                        userId,
                        SubscriptionStatus.ACTIVE,
                        today,
                        until)
                .stream()
                .map(subscription -> new UpcomingDeductionResponse(
                        subscription.getSubscriptionId(),
                        subscription.getUserId(),
                        subscription.getPlanName(),
                        subscription.getEndDate(),
                        subscription.getStatus(),
                        subscription.isAutoPay(),
                        "Upcoming automatic deduction on "
                                + subscription.getEndDate()
                                + " for plan "
                                + subscription.getPlanName()
                                + ". Turn off autopay to stop this charge."
                ))
                .toList();
    }

    private SubscriptionResponse convertToResponse(
            Subscription subscription) {

        return new SubscriptionResponse(
                subscription.getSubscriptionId(),
                subscription.getUserId(),
                subscription.getPlanName(),
                subscription.getStartDate(),
                subscription.getEndDate(),
                subscription.getStatus(),
                subscription.isAutoPay()
        );
    }
}