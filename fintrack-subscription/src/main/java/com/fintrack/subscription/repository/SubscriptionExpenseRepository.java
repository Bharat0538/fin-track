package com.fintrack.subscription.repository;

import com.fintrack.subscription.entity.SubscriptionExpense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface SubscriptionExpenseRepository extends JpaRepository<SubscriptionExpense, String> {
    
    @Query("SELECT e.merchant, e.amount, COUNT(e.id) as expenseCount " +
           "FROM SubscriptionExpense e " +
           "WHERE e.userId = :userId AND e.expenseDate >= :startDate " +
           "GROUP BY e.merchant, e.amount " +
           "HAVING COUNT(e.id) >= 3")
    List<Object[]> findPotentialSubscriptions(@Param("userId") String userId, @Param("startDate") LocalDate startDate);
    
    @Query("SELECT DISTINCT e.userId FROM SubscriptionExpense e")
    List<String> findDistinctUserIds();
}
