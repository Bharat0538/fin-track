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

import java.time.LocalDateTime;

@Entity
@Table(name = "expense_audit_log", schema = "expense")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExpenseAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false, columnDefinition = "uuid")
    private String id;

    @Column(name = "expense_id", nullable = false, columnDefinition = "uuid")
    private String expenseId;

    @Column(name = "actor_id", nullable = false, columnDefinition = "uuid")
    private String actorId;

    @Column(name = "action", nullable = false)
    private String action;

    @Column(name = "old_values", columnDefinition = "jsonb")
    private String oldValues; // mapped as string/json

    @Column(name = "new_values", columnDefinition = "jsonb")
    private String newValues; // mapped as string/json

    @Column(name = "ip_address", columnDefinition = "inet")
    private String ipAddress; // handled as string for simplicity, or specific hypersistence type

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
