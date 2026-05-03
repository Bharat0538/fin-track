package com.fintrack.budget.repository;

import com.fintrack.budget.entity.Budget;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

import java.util.Optional;

@Repository
public interface BudgetRepository extends JpaRepository<Budget, String> {
    Page<Budget> findByUserIdAndOrgId(String userId, String orgId, Pageable pageable);
    Optional<Budget> findByIdAndUserIdAndOrgId(String id, String userId, String orgId);
    boolean existsByNameAndUserIdAndOrgId(String name, String userId, String orgId);
    
    List<Budget> findByUserIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(String userId, LocalDate date1, LocalDate date2);
    List<Budget> findByOrgIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(String orgId, LocalDate date1, LocalDate date2);
}
