package com.fintrack.expense.repository;

import com.fintrack.expense.entity.ExpensePolicy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ExpensePolicyRepository extends JpaRepository<ExpensePolicy, String> {
    Optional<ExpensePolicy> findByOrgIdAndIsActiveTrue(String orgId);
    Optional<ExpensePolicy> findByIdAndOrgId(String id, String orgId);
}
