package com.fintrack.invoice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InvoiceRequest {
    @NotBlank(message = "Vendor ID is required")
    private String vendorId;

    private String poId;  // Optional PO link

    @NotBlank(message = "Invoice number is required")
    private String invoiceNumber;

    @NotNull(message = "Amount is required")
    private BigDecimal amount;

    private BigDecimal taxAmount;

    @NotNull(message = "Total amount is required")
    private BigDecimal totalAmount;

    private String currency;

    @NotNull(message = "Invoice date is required")
    private LocalDate invoiceDate;

    private LocalDate dueDate;
    private String documentUrl;
    private List<InvoiceLineItemDto> lineItems;
    private String notes;
}
