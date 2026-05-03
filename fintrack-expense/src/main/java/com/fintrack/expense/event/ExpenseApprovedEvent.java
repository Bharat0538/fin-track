package com.fintrack.expense.event;

import com.fintrack.expense.entity.Expense;
import lombok.Getter;
import org.springframework.context.ApplicationEvent;

@Getter
public class ExpenseApprovedEvent extends ApplicationEvent {
    private final Expense expense;

    public ExpenseApprovedEvent(Object source, Expense expense) {
        super(source);
        this.expense = expense;
    }
}
