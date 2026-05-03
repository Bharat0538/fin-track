package com.fintrack.subscription.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionRequest {
    @NotBlank(message = "Name is required")
    private String name;
    
    private String provider;
    
    @NotNull(message = "Amount is required")
    private BigDecimal amount;
    
    private String currency;
    
    @NotBlank(message = "Billing cycle is required")
    private String billingCycle;
    
    private LocalDate nextBillingDate;
    private String category;
    private String notes;
    private List<UUID> sourceTxnIds;
}
