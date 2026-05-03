package com.fintrack.expense.repository;

import com.fintrack.expense.entity.ExpenseAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ExpenseAuditLogRepository extends JpaRepository<ExpenseAuditLog, String> {
    List<ExpenseAuditLog> findByExpenseIdOrderByCreatedAtDesc(String expenseId);
}
