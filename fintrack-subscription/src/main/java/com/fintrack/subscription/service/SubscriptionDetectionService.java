package com.fintrack.subscription.service;

import com.fintrack.common.event.SubscriptionDetectedEvent;
import com.fintrack.subscription.entity.Subscription;
import com.fintrack.subscription.repository.SubscriptionExpenseRepository;
import com.fintrack.subscription.repository.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class SubscriptionDetectionService {

    private final SubscriptionExpenseRepository subscriptionExpenseRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Scheduled(cron = "0 0 3 * * *") // Every day at 3 AM
    @Transactional
    public void detectSubscriptions() {
        log.info("Running automated subscription detection");
        LocalDate threeMonthsAgo = LocalDate.now().minusMonths(3);
        
        List<String> userIds = subscriptionExpenseRepository.findDistinctUserIds();
        
        for (String userId : userIds) {
            List<Object[]> potentialSubscriptions = subscriptionExpenseRepository.findPotentialSubscriptions(userId, threeMonthsAgo);
            
            for (Object[] row : potentialSubscriptions) {
                String merchant = (String) row[0];
                BigDecimal amount = (BigDecimal) row[1];
                
                // Check if we already have it tracked
                boolean exists = subscriptionRepository.findByUserId(userId).stream()
                        .anyMatch(sub -> sub.getName().equalsIgnoreCase(merchant) && 
                                  sub.getAmount().compareTo(amount) == 0);
                                  
                if (!exists) {
                    log.info("Auto-detecting subscription for user {} - Merchant: {}, Amount: {}", userId, merchant, amount);
                    
                    Subscription newSub = Subscription.builder()
                            .userId(userId)
                            .name(merchant)
                            .amount(amount)
                            .billingCycle("MONTHLY") // Default guess
                            .status("ACTIVE")
                            .autoDetected(true)
                            .build();
                            
                    Subscription saved = subscriptionRepository.save(newSub);
                    
                    eventPublisher.publishEvent(new SubscriptionDetectedEvent(this, saved.getId(), userId));
                }
            }
        }
    }
}
