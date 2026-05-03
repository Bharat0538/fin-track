package com.fintrack.common.event;

import lombok.Getter;

@Getter
public class ExpenseRejectedEvent extends FinTrackEvent {
    private final String expenseId;
    private final String userId;

    public ExpenseRejectedEvent(Object source, String expenseId, String userId) {
        super(source);
        this.expenseId = expenseId;
        this.userId = userId;
    }
}
