package com.fintrack.common.event;

import lombok.Getter;

@Getter
public class SavingsGoalReachedEvent extends FinTrackEvent {
    private final String savingsGoalId;

    public SavingsGoalReachedEvent(Object source, String savingsGoalId) {
        super(source);
        this.savingsGoalId = savingsGoalId;
    }
}
