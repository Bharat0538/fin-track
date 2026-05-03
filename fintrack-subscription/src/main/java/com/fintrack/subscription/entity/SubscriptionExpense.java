package com.fintrack.subscription.entity;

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
import java.time.LocalDateTime;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import java.util.UUID;

@Entity
@Table(name = "subscription_expenses", schema = "subscription")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class SubscriptionExpense extends AuditEntity {

    @Id
    @Builder.Default
    private String id = UUID.randomUUID().toString();

    private String userId;
    private String orgId;
    private String sourceId;
    private String merchant;
    private BigDecimal amount;
    private String currency;
    private LocalDate expenseDate;

    @CreationTimestamp
    private LocalDateTime createdAt;
    
    @UpdateTimestamp
    private LocalDateTime updatedAt;
    
    private String createdBy;
}
