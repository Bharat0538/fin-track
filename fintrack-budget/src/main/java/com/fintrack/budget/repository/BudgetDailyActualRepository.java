package com.fintrack.budget.repository;

import com.fintrack.budget.entity.BudgetDailyActual;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface BudgetDailyActualRepository extends JpaRepository<BudgetDailyActual, Object> {
    
    List<BudgetDailyActual> findByBudgetIdOrderByDateAsc(UUID budgetId);
    
    Optional<BudgetDailyActual> findByBudgetIdAndDateAndCategory(UUID budgetId, LocalDate date, String category);
    
    List<BudgetDailyActual> findByBudgetIdAndCategoryAndDateGreaterThanEqualOrderByDateAsc(UUID budgetId, String category, LocalDate date);
}
