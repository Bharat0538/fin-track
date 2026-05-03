package com.fintrack.invoice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PurchaseOrderResponse {
    private String id;
    private String orgId;
    private String vendorId;
    private String vendorName;
    private String poNumber;
    private BigDecimal totalAmount;
    private String currency;
    private String status;
    private LocalDate issueDate;
    private LocalDate expiryDate;
    private String description;
    private String lineItems;
    private String createdBy;
    private LocalDateTime createdAt;
}
