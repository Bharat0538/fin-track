package com.fintrack.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.GenericGenerator;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "user_preferences", schema = "notification")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserPreference {

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;

    @Column(name = "budget_alert_email")
    @Builder.Default
    private Boolean budgetAlertEmail = true;

    @Column(name = "budget_alert_push")
    @Builder.Default
    private Boolean budgetAlertPush = true;

    @Column(name = "expense_approval_email")
    @Builder.Default
    private Boolean expenseApprovalEmail = true;

    @Column(name = "expense_approval_push")
    @Builder.Default
    private Boolean expenseApprovalPush = true;

    @Column(name = "invoice_due_email")
    @Builder.Default
    private Boolean invoiceDueEmail = true;

    @Column(name = "subscription_alert_push")
    @Builder.Default
    private Boolean subscriptionAlertPush = true;

    @Column(name = "recurring_detected_push")
    @Builder.Default
    private Boolean recurringDetectedPush = true;

    @Column(name = "digest_frequency")
    @Builder.Default
    private String digestFrequency = "WEEKLY";

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
