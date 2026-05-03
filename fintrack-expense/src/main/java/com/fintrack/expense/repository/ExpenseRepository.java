package com.fintrack.expense.repository;

import com.fintrack.expense.entity.Expense;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ExpenseRepository extends JpaRepository<Expense, String> {
    Page<Expense> findByUserId(String userId, Pageable pageable);
    List<Expense> findByUserId(String userId);
    Page<Expense> findByOrgId(String orgId, Pageable pageable);
    Optional<Expense> findByIdAndUserId(String id, String userId);

    @org.springframework.data.jpa.repository.Query("SELECT SUM(e.amount) FROM Expense e WHERE e.userId = :userId AND e.expenseDate >= :since")
    java.math.BigDecimal sumAmountByUserIdAndDateAfter(String userId, java.time.LocalDate since);

    @org.springframework.data.jpa.repository.Query("SELECT e.category, SUM(e.amount) FROM Expense e WHERE e.userId = :userId GROUP BY e.category")
    java.util.List<Object[]> sumAmountByUserIdGroupByCategory(String userId);

    @org.springframework.data.jpa.repository.Query(value = "SELECT CAST(e.expense_date AS DATE) as date, SUM(e.amount) FROM expense.expenses e WHERE e.user_id = :userId AND e.expense_date >= :since GROUP BY CAST(e.expense_date AS DATE) ORDER BY date", nativeQuery = true)
    java.util.List<Object[]> getDailyExpenses(String userId, java.time.LocalDate since);
}
