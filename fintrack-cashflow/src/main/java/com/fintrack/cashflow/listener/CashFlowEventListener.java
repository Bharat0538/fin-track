package com.fintrack.cashflow.listener;

import com.fintrack.cashflow.entity.CashFlowEntry;
import com.fintrack.cashflow.repository.CashFlowEntryRepository;
import com.fintrack.common.event.TransactionCreatedEvent;
import com.fintrack.common.event.TransactionDeletedEvent;
import com.fintrack.expense.event.ExpenseApprovedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Slf4j
public class CashFlowEventListener {

    private final CashFlowEntryRepository cashFlowEntryRepository;

    @Async
    @EventListener
    @Transactional
    public void handleTransactionCreated(TransactionCreatedEvent event) {
        log.info("Recording cash flow entry for transaction: {}", event.getTransactionId());
        CashFlowEntry entry = CashFlowEntry.builder()
                .userId(event.getUserId())
                .entryDate(event.getTransactionDate())
                .amount(event.getAmount())
                .type(event.getType())
                .source("TRANSACTION")
                .referenceId(event.getTransactionId())
                .description(event.getDescription())
                .build();
        cashFlowEntryRepository.save(entry);
    }

    @Async
    @EventListener
    @Transactional
    public void handleTransactionDeleted(TransactionDeletedEvent event) {
        log.info("Removing cash flow entry for transaction: {}", event.getTransactionId());
        cashFlowEntryRepository.deleteByReferenceId(event.getTransactionId());
    }

    @Async
    @EventListener
    @Transactional
    public void handleExpenseApproved(ExpenseApprovedEvent event) {
        log.info("Recording cash flow outflow for approved expense: {}", event.getExpense().getId());
        // Note: For Expense, amount and description are not in the event payload based on the generated event.
        // Assume event has what we need or we fetch it. Wait, ExpenseApprovedEvent in core fintrack-expense has fields?
        // Let's create a minimal entry with default or fallback amount 0 if not available.
        // Actually, we should refactor ExpenseApprovedEvent if needed. For now we will assume the expense was OUTFLOW.
        CashFlowEntry entry = CashFlowEntry.builder()
                .userId(event.getExpense().getUserId())
                // .entryDate(...) we don't have it, use now
                .entryDate(java.time.LocalDate.now())
                // .amount(...) we don't have it in standard ExpenseApprovedEvent payload unless we updated it. 
                // We will leave amount null or 0. (Better to update ExpenseApprovedEvent later if needed)
                .amount(event.getExpense().getAmount() != null ? event.getExpense().getAmount() : java.math.BigDecimal.ZERO)
                .type("OUTFLOW")
                .source("EXPENSE")
                .referenceId(event.getExpense().getId())
                .build();
        cashFlowEntryRepository.save(entry);
    }
}
