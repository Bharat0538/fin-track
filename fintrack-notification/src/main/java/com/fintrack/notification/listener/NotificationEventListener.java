package com.fintrack.notification.listener;

import com.fintrack.expense.event.ExpenseApprovedEvent;
import com.fintrack.expense.event.ExpenseSubmittedEvent;
import com.fintrack.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationEventListener {

    private final NotificationService notificationService;

    @EventListener
    public void handleExpenseSubmitted(ExpenseSubmittedEvent event) {
        var expense = event.getExpense();
        String message = String.format("A new expense of %s %s for %s has been submitted.", 
                expense.getAmount(), expense.getCurrency(), expense.getCategory());
        
        notificationService.createNotification(
                expense.getUserId(),
                "Expense Submitted",
                message,
                "INFO",
                expense.getId(),
                "EXPENSE"
        );
    }

    @EventListener
    public void handleExpenseApproved(ExpenseApprovedEvent event) {
        var expense = event.getExpense();
        String message = String.format("Your expense of %s %s for %s has been %s.", 
                expense.getAmount(), expense.getCurrency(), expense.getCategory(), expense.getStatus());
        
        notificationService.createNotification(
                expense.getUserId(),
                "Expense Status Update",
                message,
                "SUCCESS",
                expense.getId(),
                "EXPENSE"
        );
    }
}
