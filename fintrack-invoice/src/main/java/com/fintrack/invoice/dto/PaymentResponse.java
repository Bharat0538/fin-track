package com.fintrack.invoice.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
public class PaymentResponse {
    private String id;
    private String status;
    private LocalDate paidDate;
    private BigDecimal paidAmount;
}
