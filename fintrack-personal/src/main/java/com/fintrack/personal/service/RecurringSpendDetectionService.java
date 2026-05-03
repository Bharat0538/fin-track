package com.fintrack.personal.service;

import com.fintrack.personal.entity.Frequency;
import com.fintrack.personal.entity.RecurringPattern;
import com.fintrack.personal.entity.Transaction;
import com.fintrack.personal.repository.RecurringPatternRepository;
import com.fintrack.personal.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecurringSpendDetectionService {

    private final TransactionRepository transactionRepository;
    private final RecurringPatternRepository recurringPatternRepository;

    @Transactional
    public void detectForUser(String userId) {
        log.info("Starting recurring spend detection for user: {}", userId);
        
        // Fetch 6 months of expenses
        LocalDate sixMonthsAgo = LocalDate.now().minusMonths(6);
        List<Transaction> recentExpenses = transactionRepository
            .findByUserIdAndType(userId, "EXPENSE")
            .stream()
            .filter(t -> t.getTransactionDate().isAfter(sixMonthsAgo) || t.getTransactionDate().isEqual(sixMonthsAgo))
            .filter(t -> t.getMerchant() != null && !t.getMerchant().trim().isEmpty())
            .filter(t -> t.getIsExcludedFromBudget() == null || !t.getIsExcludedFromBudget())
            .toList();

        // Group by normalized merchant name
        Map<String, List<Transaction>> byMerchant = recentExpenses.stream()
            .collect(Collectors.groupingBy(t -> normalize(t.getMerchant())));

        byMerchant.forEach((normalizedMerchant, txns) -> {
            if (txns.size() < 2) return; // Need at least 2 to detect a pattern
            
            // Sort by date ascending
            txns.sort(Comparator.comparing(Transaction::getTransactionDate));
            
            analyzePattern(UUID.fromString(userId), normalizedMerchant, txns);
        });
        
        log.info("Finished recurring spend detection for user: {}", userId);
    }

    private void analyzePattern(UUID userId, String normalizedMerchant, List<Transaction> txns) {
        // Calculate average amount
        BigDecimal sumAmount = txns.stream()
                .map(Transaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal avgAmount = sumAmount.divide(BigDecimal.valueOf(txns.size()), 2, RoundingMode.HALF_UP);
        
        // Calculate amount variance (simple max deviation percentage)
        BigDecimal maxDeviation = txns.stream()
                .map(t -> t.getAmount().subtract(avgAmount).abs())
                .max(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);
        
        BigDecimal variancePct = maxDeviation.divide(avgAmount, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100));
        
        // Calculate intervals between transactions
        List<Long> intervals = new ArrayList<>();
        for (int i = 1; i < txns.size(); i++) {
            long days = ChronoUnit.DAYS.between(
                    txns.get(i-1).getTransactionDate(), 
                    txns.get(i).getTransactionDate());
            intervals.add(days);
        }
        
        // Determine median interval
        intervals.sort(Long::compareTo);
        long medianInterval = intervals.get(intervals.size() / 2);
        
        // Determine frequency
        Frequency frequency = determineFrequency(medianInterval);
        if (frequency == null) return; // Not a recognized recurring pattern
        
        // Determine confidence (0-100)
        // High variance = low confidence. High number of occurrences = high confidence.
        double confidence = 100.0;
        if (variancePct.doubleValue() > 20.0) confidence -= 20.0;
        else if (variancePct.doubleValue() > 10.0) confidence -= 10.0;
        
        // Standardize intervals: check if the actual intervals deviate largely from median
        long maxIntervalDeviation = intervals.stream()
                .map(i -> Math.abs(i - medianInterval))
                .max(Long::compareTo)
                .orElse(0L);
                
        if (maxIntervalDeviation > 5) confidence -= 20.0;
        else if (maxIntervalDeviation > 2) confidence -= 10.0;
        
        // Bonus for many occurrences
        if (txns.size() >= 5) confidence += 10.0;
        else if (txns.size() == 2) confidence -= 15.0; // Hard to be sure with just 2
        
        confidence = Math.min(100.0, Math.max(0.0, confidence));
        
        // Only save patterns with decent confidence
        if (confidence < 40.0) return;
        
        // Save or update pattern
        LocalDate lastSeen = txns.get(txns.size() - 1).getTransactionDate();
        LocalDate nextExpected = calculateNextExpected(lastSeen, frequency);
        
        Optional<RecurringPattern> existingOpt = recurringPatternRepository
                .findByUserIdAndNormalizedName(userId, normalizedMerchant);
                
        if (existingOpt.isPresent()) {
            RecurringPattern existing = existingOpt.get();
            // Don't update if it's already linked to a subscription
            if (existing.getLinkedSubscriptionId() != null) return;
            
            existing.setAverageAmount(avgAmount);
            existing.setAmountVariance(variancePct);
            existing.setFrequency(frequency);
            existing.setLastSeenDate(lastSeen);
            existing.setNextExpectedDate(nextExpected);
            existing.setOccurrenceCount(txns.size());
            existing.setConfidence(BigDecimal.valueOf(confidence));
            recurringPatternRepository.save(existing);
        } else {
            RecurringPattern newPattern = RecurringPattern.builder()
                    .userId(userId)
                    .merchant(txns.get(txns.size() - 1).getMerchant()) // Use the raw merchant name from latest txn
                    .normalizedName(normalizedMerchant)
                    .averageAmount(avgAmount)
                    .amountVariance(variancePct)
                    .frequency(frequency)
                    .lastSeenDate(lastSeen)
                    .nextExpectedDate(nextExpected)
                    .occurrenceCount(txns.size())
                    .confidence(BigDecimal.valueOf(confidence))
                    .isActive(true)
                    .build();
            recurringPatternRepository.save(newPattern);
        }
    }
    
    private Frequency determineFrequency(long medianIntervalDays) {
        if (medianIntervalDays >= 5 && medianIntervalDays <= 9) return Frequency.WEEKLY;
        if (medianIntervalDays >= 25 && medianIntervalDays <= 35) return Frequency.MONTHLY;
        if (medianIntervalDays >= 85 && medianIntervalDays <= 95) return Frequency.QUARTERLY;
        if (medianIntervalDays >= 350 && medianIntervalDays <= 380) return Frequency.ANNUAL;
        return null;
    }
    
    private LocalDate calculateNextExpected(LocalDate lastSeen, Frequency freq) {
        return switch (freq) {
            case WEEKLY -> lastSeen.plusWeeks(1);
            case MONTHLY -> lastSeen.plusMonths(1);
            case QUARTERLY -> lastSeen.plusMonths(3);
            case ANNUAL -> lastSeen.plusYears(1);
        };
    }

    private String normalize(String merchant) {
        if (merchant == null) return "unknown";
        return merchant.toLowerCase()
            .replaceAll("[^a-z0-9\\s]", "")
            .replaceAll("\\s+", " ")
            .trim();
    }
}
