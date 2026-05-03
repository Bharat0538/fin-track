package com.fintrack.vendor.entity;

import com.fintrack.common.audit.AuditEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "vendor_spend", schema = "vendor")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class VendorSpend extends AuditEntity {

    @Id
    @Builder.Default
    private String id = UUID.randomUUID().toString();

    private String orgId;
    private String vendorId;
    private String sourceId; // Reference to invoice id
    private String sourceType; // "INVOICE"
    private BigDecimal amount;
    private String currency;
    private LocalDate spendDate;
}
