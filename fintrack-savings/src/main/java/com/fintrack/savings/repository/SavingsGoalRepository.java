package com.fintrack.savings.repository;

import com.fintrack.savings.entity.SavingsGoal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SavingsGoalRepository extends JpaRepository<SavingsGoal, String> {
    Page<SavingsGoal> findByUserId(String userId, Pageable pageable);
    Optional<SavingsGoal> findByIdAndUserId(String id, String userId);

    @org.springframework.data.jpa.repository.Query("SELECT SUM(s.currentAmount) FROM SavingsGoal s WHERE s.userId = :userId AND s.status = 'ACTIVE'")
    java.math.BigDecimal sumCurrentAmountByUserId(String userId);

    @org.springframework.data.jpa.repository.Query("SELECT SUM(s.targetAmount) FROM SavingsGoal s WHERE s.userId = :userId AND s.status = 'ACTIVE'")
    java.math.BigDecimal sumTargetAmountByUserId(String userId);
}
