package com.fintrack.common.event;

import lombok.Getter;

@Getter
public class BudgetAlertEvent extends FinTrackEvent {
    private final String budgetId;
    private final String categoryId;
    private final String alertType;

    public BudgetAlertEvent(Object source, String budgetId, String categoryId, String alertType) {
        super(source);
        this.budgetId = budgetId;
        this.categoryId = categoryId;
        this.alertType = alertType;
    }
}
