package com.fintrack.common.event;

import lombok.Getter;
import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
public class TransactionCreatedEvent extends FinTrackEvent {
    private final String transactionId;
    private final String userId;
    private final BigDecimal amount;
    private final String type;
    private final LocalDate transactionDate;
    private final String categoryName;
    private final String description;
    private final boolean excludedFromBudget;

    public TransactionCreatedEvent(Object source, String transactionId, String userId, BigDecimal amount, String type,
            LocalDate transactionDate, String categoryName, String description, boolean excludedFromBudget) {
        super(source);
        this.transactionId = transactionId;
        this.userId = userId;
        this.amount = amount;
        this.type = type;
        this.transactionDate = transactionDate;
        this.categoryName = categoryName;
        this.description = description;
        this.excludedFromBudget = excludedFromBudget;
    }
}
