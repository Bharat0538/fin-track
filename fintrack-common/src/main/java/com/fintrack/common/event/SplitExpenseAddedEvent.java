package com.fintrack.common.event;

import lombok.Getter;

@Getter
public class SplitExpenseAddedEvent extends FinTrackEvent {
    private final String splitId;
    private final String expenseId;

    public SplitExpenseAddedEvent(Object source, String splitId, String expenseId) {
        super(source);
        this.splitId = splitId;
        this.expenseId = expenseId;
    }
}
