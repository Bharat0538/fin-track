package com.fintrack.personal.repository;

import com.fintrack.personal.entity.Transaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, String> {
    Page<Transaction> findByUserId(String userId, Pageable pageable);
    List<Transaction> findByUserIdAndType(String userId, String type);
    
    Page<Transaction> findByUserIdAndAccountId(String userId, String accountId, Pageable pageable);
    Optional<Transaction> findByIdAndUserId(String id, String userId);

    @org.springframework.data.jpa.repository.Query("SELECT SUM(t.amount) FROM Transaction t WHERE t.userId = :userId AND t.type = :type AND t.transactionDate >= :since")
    java.math.BigDecimal sumAmountByUserIdAndTypeAndDateAfter(String userId, String type, java.time.LocalDate since);

    @org.springframework.data.jpa.repository.Query("SELECT t.category.name, SUM(t.amount) FROM Transaction t WHERE t.userId = :userId AND t.type = 'EXPENSE' GROUP BY t.category.name")
    java.util.List<Object[]> sumAmountByUserIdGroupByCategory(String userId);

    @org.springframework.data.jpa.repository.Query(value = "SELECT CAST(p.transaction_date AS DATE) as date, SUM(CASE WHEN p.type = 'INCOME' THEN p.amount ELSE 0 END) as income, SUM(CASE WHEN p.type = 'EXPENSE' THEN p.amount ELSE 0 END) as expense FROM personal.transactions p WHERE p.user_id = :userId AND p.transaction_date >= :since GROUP BY CAST(p.transaction_date AS DATE) ORDER BY date", nativeQuery = true)
    java.util.List<Object[]> getDailyTrends(String userId, java.time.LocalDate since);
}
