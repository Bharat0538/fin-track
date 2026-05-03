package com.fintrack.personal.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "bank_accounts", schema = "personal")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BankAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private String id;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(name = "account_name", nullable = false)
    private String accountName;

    @Column(name = "institution")
    private String institution;

    @Column(name = "account_type", nullable = false)
    private String accountType;

    @Column(name = "account_number_masked")
    private String accountNumberMasked;

    @Column(name = "currency")
    @Builder.Default
    private String currency = "USD";

    @Column(name = "current_balance")
    private BigDecimal currentBalance;

    @Column(name = "balance_as_of")
    private LocalDateTime balanceAsOf;

    @Column(name = "is_active")
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "color")
    private String color;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
