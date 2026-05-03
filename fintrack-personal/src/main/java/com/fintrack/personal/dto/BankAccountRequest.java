package com.fintrack.personal.dto;

import jakarta.validation.constraints.NotBlank;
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
public class BankAccountRequest {
    @NotBlank(message = "Account name is required")
    private String accountName;
    
    private String institution;
    
    @NotBlank(message = "Account type is required (e.g. CHECKING, SAVINGS, CREDIT)")
    private String accountType;
    
    private String accountNumberMasked;
    private String currency;
    private BigDecimal currentBalance;
    private LocalDateTime balanceAsOf;
    private String color;
}
