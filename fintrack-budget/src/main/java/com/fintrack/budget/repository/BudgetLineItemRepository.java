package com.fintrack.budget.repository;

import com.fintrack.budget.entity.BudgetLineItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BudgetLineItemRepository extends JpaRepository<BudgetLineItem, String> {
    List<BudgetLineItem> findByBudgetId(String budgetId);
    Optional<BudgetLineItem> findByBudgetIdAndCategory(String budgetId, String category);
    void deleteByBudgetId(String budgetId);
}
