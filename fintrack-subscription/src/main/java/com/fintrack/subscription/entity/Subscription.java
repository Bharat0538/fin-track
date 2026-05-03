package com.fintrack.subscription.entity;

import io.hypersistence.utils.hibernate.type.array.ListArrayType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Type;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "subscriptions", schema = "subscription")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Subscription {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private String id;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "provider")
    private String provider;

    @Column(name = "amount", nullable = false)
    private BigDecimal amount;

    @Column(name = "currency")
    @Builder.Default
    private String currency = "USD";

    @Column(name = "billing_cycle", nullable = false)
    private String billingCycle;

    @Column(name = "next_billing_date")
    private LocalDate nextBillingDate;

    @Column(name = "category")
    private String category;

    @Column(name = "status")
    @Builder.Default
    private String status = "ACTIVE";

    @Column(name = "auto_detected")
    @Builder.Default
    private Boolean autoDetected = false;

    @Column(name = "detection_confidence")
    private BigDecimal detectionConfidence;

    @Column(name = "source_pattern_id")
    private UUID sourcePatternId;

    @Column(name = "converted_from_detection")
    @Builder.Default
    private Boolean convertedFromDetection = false;

    @Type(ListArrayType.class)
    @Column(name = "source_txn_ids", columnDefinition = "uuid[]")
    private List<UUID> sourceTxnIds;

    @Column(name = "notes")
    private String notes;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
