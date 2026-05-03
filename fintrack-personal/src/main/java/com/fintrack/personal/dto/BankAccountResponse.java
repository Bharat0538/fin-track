package com.fintrack.personal.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BankAccountResponse {
    private String id;
    private String userId;
    private String accountName;
    private String institution;
    private String accountType;
    private String accountNumberMasked;
    private String currency;
    private BigDecimal currentBalance;
    private LocalDateTime balanceAsOf;
    private Boolean isActive;
    private String color;
    private LocalDateTime createdAt;
}
