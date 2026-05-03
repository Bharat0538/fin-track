package com.fintrack.subscription.service;

import com.fintrack.common.exception.BusinessException;
import com.fintrack.subscription.dto.SubscriptionRequest;
import com.fintrack.subscription.dto.SubscriptionResponse;
import com.fintrack.subscription.entity.Subscription;
import com.fintrack.subscription.repository.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SubscriptionService {

    private final SubscriptionRepository subscriptionRepository;

    @Transactional
    public SubscriptionResponse createSubscription(String userId, SubscriptionRequest request) {
        Subscription subscription = Subscription.builder()
                .userId(userId)
                .name(request.getName())
                .provider(request.getProvider())
                .amount(request.getAmount())
                .currency(request.getCurrency() != null ? request.getCurrency() : "USD")
                .billingCycle(request.getBillingCycle())
                .nextBillingDate(request.getNextBillingDate())
                .category(request.getCategory())
                .notes(request.getNotes())
                .sourceTxnIds(request.getSourceTxnIds())
                .status("ACTIVE")
                .autoDetected(false)
                .build();

        Subscription saved = subscriptionRepository.save(subscription);
        log.info("Subscription created: {} for user: {}", saved.getId(), userId);
        return mapToResponse(saved);
    }

    public List<SubscriptionResponse> getUserSubscriptions(String userId) {
        return subscriptionRepository.findByUserId(userId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public Page<SubscriptionResponse> getUserSubscriptions(String userId, String status, Pageable pageable) {
        Page<Subscription> page;
        if (status == null || status.equalsIgnoreCase("ALL")) {
            page = subscriptionRepository.findByUserId(userId, pageable);
        } else {
            page = subscriptionRepository.findByUserIdAndStatus(userId, status.toUpperCase(), pageable);
        }
        return page.map(this::mapToResponse);
    }

    public SubscriptionResponse getSubscriptionById(String subscriptionId, String userId) {
        Subscription sub = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new BusinessException("SUBSCRIPTION_NOT_FOUND", "Subscription not found"));
        
        if (!sub.getUserId().equals(userId)) {
            throw new BusinessException("UNAUTHORIZED_ACCESS", "You do not have access to this subscription");
        }

        return mapToResponse(sub);
    }

    @Transactional
    public SubscriptionResponse updateStatus(String subscriptionId, String userId, String status) {
        Subscription sub = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new BusinessException("SUBSCRIPTION_NOT_FOUND", "Subscription not found"));

        if (!sub.getUserId().equals(userId)) {
            throw new BusinessException("UNAUTHORIZED_ACCESS", "You do not have access to this subscription");
        }

        sub.setStatus(status);
        Subscription updated = subscriptionRepository.save(sub);
        return mapToResponse(updated);
    }

    @Transactional
    public void deleteSubscription(String subscriptionId, String userId) {
        Subscription sub = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new BusinessException("SUBSCRIPTION_NOT_FOUND", "Subscription not found"));

        if (!sub.getUserId().equals(userId)) {
            throw new BusinessException("UNAUTHORIZED_ACCESS", "You do not have access to this subscription");
        }

        subscriptionRepository.delete(sub);
    }

    private SubscriptionResponse mapToResponse(Subscription s) {
        return SubscriptionResponse.builder()
                .id(s.getId())
                .userId(s.getUserId())
                .name(s.getName())
                .provider(s.getProvider())
                .amount(s.getAmount())
                .currency(s.getCurrency())
                .billingCycle(s.getBillingCycle())
                .nextBillingDate(s.getNextBillingDate())
                .category(s.getCategory())
                .status(s.getStatus())
                .autoDetected(s.getAutoDetected())
                .detectionConfidence(s.getDetectionConfidence())
                .sourceTxnIds(s.getSourceTxnIds())
                .notes(s.getNotes())
                .createdAt(s.getCreatedAt())
                .updatedAt(s.getUpdatedAt())
                .build();
    }
}
