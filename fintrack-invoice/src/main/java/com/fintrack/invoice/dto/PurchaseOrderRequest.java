package com.fintrack.invoice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PurchaseOrderRequest {
    @NotBlank(message = "Vendor ID is required")
    private String vendorId;

    @NotBlank(message = "PO number is required")
    private String poNumber;

    @NotNull(message = "Total amount is required")
    private BigDecimal totalAmount;

    private String currency;

    @NotNull(message = "Issue date is required")
    private LocalDate issueDate;

    private LocalDate expiryDate;
    private String description;

    @NotBlank(message = "Line items are required")
    private String lineItems;  // JSON string
}
