package com.fintrack.budget.listener;

import com.fintrack.budget.entity.Budget;
import com.fintrack.budget.entity.BudgetDailyActual;
import com.fintrack.budget.entity.BudgetLineItem;
import com.fintrack.budget.repository.BudgetDailyActualRepository;
import com.fintrack.budget.repository.BudgetLineItemRepository;
import com.fintrack.budget.repository.BudgetRepository;
import com.fintrack.common.event.BudgetAlertEvent;
import com.fintrack.expense.event.ExpenseApprovedEvent;
import com.fintrack.common.event.TransactionCreatedEvent;
import com.fintrack.common.event.TransactionDeletedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class BudgetEventListener {

    private final BudgetRepository budgetRepository;
    private final BudgetLineItemRepository lineItemRepository;
    private final BudgetDailyActualRepository dailyActualRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Async
    @EventListener
    @Transactional
    public void handleTransactionCreated(TransactionCreatedEvent event) {
        if (event.isExcludedFromBudget() || (!"OUTFLOW".equals(event.getType()) && !"EXPENSE".equals(event.getType()))) {
            return;
        }
        
        log.info("Processing budget tracking for transaction: {}", event.getTransactionId());
        
        List<Budget> activeBudgets = budgetRepository.findByUserIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                event.getUserId(), event.getTransactionDate(), event.getTransactionDate()
        );
        
        for (Budget budget : activeBudgets) {
            updateBudgetProgress(budget, event.getCategoryName(), event.getAmount(), event.getTransactionDate());
        }
    }

    @Async
    @EventListener
    @Transactional
    public void handleTransactionDeleted(TransactionDeletedEvent event) {
        if (event.isExcludedFromBudget() || (!"OUTFLOW".equals(event.getType()) && !"EXPENSE".equals(event.getType()))) {
            return;
        }

        List<Budget> activeBudgets = budgetRepository.findByUserIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                event.getUserId(), event.getTransactionDate(), event.getTransactionDate()
        );

        for (Budget budget : activeBudgets) {
            updateBudgetProgress(budget, event.getCategoryName(), event.getAmount().negate(), event.getTransactionDate());
        }
    }

    @Async
    @EventListener
    @Transactional
    public void handleExpenseApproved(ExpenseApprovedEvent event) {
        log.info("Processing budget tracking for approved expense: {}", event.getExpense().getId());
        
        if (event.getExpense().getUserId() == null) return;

        LocalDate expenseDate = event.getExpense().getExpenseDate() != null
                ? event.getExpense().getExpenseDate()
                : LocalDate.now();
        String category = event.getExpense().getCategory() != null ? event.getExpense().getCategory() : "Uncategorized";
        
        List<Budget> activeBudgets = budgetRepository.findByUserIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                event.getExpense().getUserId(), expenseDate, expenseDate
        );
        
        for (Budget budget : activeBudgets) {
            updateBudgetProgress(budget, category, event.getExpense().getAmount(), expenseDate);
        }
    }
    
    private void updateBudgetProgress(Budget budget, String categoryName, BigDecimal amount, LocalDate transactionDate) {
        if (categoryName == null || categoryName.isBlank() || amount == null || amount.compareTo(BigDecimal.ZERO) == 0) return;
        
        List<BudgetLineItem> items = lineItemRepository.findByBudgetId(budget.getId());
        
        // Find matching category line item
        Optional<BudgetLineItem> matchingItem = items.stream()
                .filter(i -> i.getCategory().equalsIgnoreCase(categoryName))
                .findFirst();
                
        // If exact category not found, try to find a catch-all or simply add one?
        // Let's only update if the category was planned in the budget
        if (matchingItem.isPresent()) {
            BudgetLineItem item = matchingItem.get();
            BigDecimal oldActual = item.getActualAmount() != null ? item.getActualAmount() : BigDecimal.ZERO;
            BigDecimal newActual = oldActual.add(amount);
            if (newActual.compareTo(BigDecimal.ZERO) < 0) {
                newActual = BigDecimal.ZERO;
            }
            
            item.setActualAmount(newActual);
            lineItemRepository.save(item);
            
            // Maintain budget_daily_actuals for drift tracking
            BigDecimal runningPlanned = determineRunningPlanned(budget, item, transactionDate);
            
            // Note: budget.getId() is likely a String based on the lint errors. In other places UUID.fromString is used.
            UUID budgetUuid = UUID.fromString(budget.getId());
            
            Optional<BudgetDailyActual> dailyActualOpt = dailyActualRepository
                .findByBudgetIdAndDateAndCategory(budgetUuid, transactionDate, item.getCategory());
                
            if (dailyActualOpt.isPresent()) {
                BudgetDailyActual dailyActual = dailyActualOpt.get();
                dailyActual.setCumulativeActual(newActual);
                dailyActual.setRunningPlanned(runningPlanned);
                dailyActualRepository.save(dailyActual);
            } else {
                BudgetDailyActual dailyActual = BudgetDailyActual.builder()
                    .budgetId(budgetUuid)
                    .date(transactionDate)
                    .category(item.getCategory())
                    .cumulativeActual(newActual)
                    .runningPlanned(runningPlanned)
                    .build();
                dailyActualRepository.save(dailyActual);
            }
            
            // Cascade update future daily actuals for this category
            List<BudgetDailyActual> futureActuals = dailyActualRepository
                .findByBudgetIdAndCategoryAndDateGreaterThanEqualOrderByDateAsc(
                    budgetUuid, item.getCategory(), transactionDate.plusDays(1));
            
            for (BudgetDailyActual futureActual : futureActuals) {
                futureActual.setCumulativeActual(futureActual.getCumulativeActual().add(amount));
                futureActual.setRunningPlanned(determineRunningPlanned(budget, item, futureActual.getDate()));
                dailyActualRepository.save(futureActual);
            }
            
            // Check alert threshold
            BigDecimal thresholdPct = item.getAlertThresholdPct() != null ? item.getAlertThresholdPct() : new BigDecimal("80.0");
            BigDecimal thresholdValue = item.getPlannedAmount().multiply(thresholdPct).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
            
            if (oldActual.compareTo(thresholdValue) < 0 && newActual.compareTo(thresholdValue) >= 0) {
                log.warn("Budget alert triggered for Budget: {}, Category: {}", budget.getId(), item.getCategory());
                eventPublisher.publishEvent(new BudgetAlertEvent(
                        this, budget.getId(), item.getCategory(), "THRESHOLD_EXCEEDED"
                ));
            }
        }
    }

    private BigDecimal determineRunningPlanned(Budget budget, BudgetLineItem item, LocalDate date) {
        if (date.isBefore(budget.getStartDate())) return BigDecimal.ZERO;
        if (date.isAfter(budget.getEndDate())) return item.getPlannedAmount();
        
        long totalDays = java.time.temporal.ChronoUnit.DAYS.between(budget.getStartDate(), budget.getEndDate()) + 1;
        long elapsedDays = java.time.temporal.ChronoUnit.DAYS.between(budget.getStartDate(), date) + 1;
        
        if (totalDays <= 0) return item.getPlannedAmount();
        
        return item.getPlannedAmount()
            .multiply(BigDecimal.valueOf(elapsedDays))
            .divide(BigDecimal.valueOf(totalDays), 2, RoundingMode.HALF_UP);
    }
}
