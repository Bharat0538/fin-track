package com.fintrack.subscription.listener;

import com.fintrack.expense.event.ExpenseApprovedEvent;
import com.fintrack.common.event.TransactionCreatedEvent;
import com.fintrack.subscription.entity.SubscriptionExpense;
import com.fintrack.subscription.repository.SubscriptionExpenseRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Slf4j
public class SubscriptionEventListener {

    private final SubscriptionExpenseRepository subscriptionExpenseRepository;

    @Async
    @EventListener
    @Transactional
    public void handleTransactionCreated(TransactionCreatedEvent event) {
        if (!"OUTFLOW".equals(event.getType()) && !"EXPENSE".equals(event.getType())) {
            return;
        }
        
        log.info("Recording potential subscription expense from transaction: {}", event.getTransactionId());
        SubscriptionExpense expense = SubscriptionExpense.builder()
                .userId(event.getUserId())
                .sourceId(event.getTransactionId())
                .merchant(event.getDescription()) // Using description as merchant for personal tx
                .amount(event.getAmount())
                .expenseDate(event.getTransactionDate())
                .build();
        subscriptionExpenseRepository.save(expense);
    }

    @Async
    @EventListener
    @Transactional
    public void handleExpenseApproved(ExpenseApprovedEvent event) {
        log.info("Recording potential subscription expense from approved expense: {}", event.getExpense().getId());
        SubscriptionExpense expense = SubscriptionExpense.builder()
                .userId(event.getExpense().getUserId())
                .orgId(event.getExpense().getOrgId())
                .sourceId(event.getExpense().getId())
                .merchant(event.getExpense().getMerchant() != null ? event.getExpense().getMerchant() : "Unknown Vendor")
                .amount(event.getExpense().getAmount())
                .currency(event.getExpense().getCurrency())
                .expenseDate(java.time.LocalDate.now()) // Assuming no specific expenseDate in event payload, use today
                .build();
        subscriptionExpenseRepository.save(expense);
    }
}
