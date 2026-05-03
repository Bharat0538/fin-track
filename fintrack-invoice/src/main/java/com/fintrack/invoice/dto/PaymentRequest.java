package com.fintrack.invoice.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class PaymentRequest {
    @NotNull(message = "paidDate is required")
    private LocalDate paidDate;
    
    @NotNull(message = "amount is required")
    private BigDecimal amount;
    
    private String paymentReference;
    private String paymentMethod;
    private String notes;
}
