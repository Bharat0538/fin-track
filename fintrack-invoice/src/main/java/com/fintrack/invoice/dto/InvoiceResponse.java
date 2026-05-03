package com.fintrack.invoice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InvoiceResponse {
    private String id;
    private String orgId;
    private String vendorId;
    private String vendorName;
    private String poId;
    private String poNumber;
    private String invoiceNumber;
    private BigDecimal amount;
    private BigDecimal taxAmount;
    private BigDecimal totalAmount;
    private String currency;
    private String status;
    private LocalDate invoiceDate;
    private LocalDate dueDate;
    private LocalDate paidDate;
    private String documentUrl;
    private String ocrExtracted;
    private BigDecimal ocrConfidence;
    private List<InvoiceLineItemDto> lineItems;
    private String notes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
