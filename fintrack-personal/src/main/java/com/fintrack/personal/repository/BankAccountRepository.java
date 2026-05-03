package com.fintrack.personal.repository;

import com.fintrack.personal.entity.BankAccount;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface BankAccountRepository extends JpaRepository<BankAccount, String> {
    Page<BankAccount> findByUserId(String userId, Pageable pageable);
    Optional<BankAccount> findByIdAndUserId(String id, String userId);

    @org.springframework.data.jpa.repository.Query("SELECT SUM(b.currentBalance) FROM BankAccount b WHERE b.userId = :userId AND b.isActive = true")
    java.math.BigDecimal sumBalanceByUserId(String userId);
}
