package com.fintrack.expense.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "expense_policies", schema = "expense")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExpensePolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private String id;

    @Column(name = "org_id", nullable = false)
    private String orgId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "max_amount")
    private BigDecimal maxAmount;

    @Column(name = "allowed_categories", columnDefinition = "jsonb")
    private String allowedCategories; // mapped as string/json

    @Column(name = "requires_receipt_above")
    private BigDecimal requiresReceiptAbove;

    @Column(name = "auto_approve_below")
    private BigDecimal autoApproveBelow;

    @Column(name = "is_active")
    @Builder.Default
    private Boolean isActive = true;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
