package com.fintrack.cashflow.repository;

import com.fintrack.cashflow.entity.CashFlowEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface CashFlowEntryRepository extends JpaRepository<CashFlowEntry, String> {
    
    @Query("SELECT e.entryDate, " +
           "SUM(CASE WHEN e.type = 'INFLOW' THEN e.amount ELSE 0 END), " +
           "SUM(CASE WHEN e.type = 'OUTFLOW' THEN e.amount ELSE 0 END) " +
           "FROM CashFlowEntry e " +
           "WHERE e.userId = :userId AND e.entryDate >= :startDate " +
           "GROUP BY e.entryDate ORDER BY e.entryDate ASC")
    List<Object[]> getDailyCashflow(@Param("userId") String userId, @Param("startDate") LocalDate startDate);
    
    Optional<CashFlowEntry> findByReferenceId(String referenceId);
    
    void deleteByReferenceId(String referenceId);
}
