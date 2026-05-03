package com.fintrack.budget.repository;

import com.fintrack.budget.entity.BudgetSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface BudgetSnapshotRepository extends JpaRepository<BudgetSnapshot, String> {
    List<BudgetSnapshot> findByBudgetIdOrderBySnapshotDateDesc(String budgetId);
    Optional<BudgetSnapshot> findByBudgetIdAndSnapshotDate(String budgetId, LocalDate snapshotDate);
}
