package com.fintrack.tax.repository;

import com.fintrack.tax.entity.Deduction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DeductionRepository extends JpaRepository<Deduction, String> {
    List<Deduction> findByTaxYearId(String taxYearId);
    List<Deduction> findByUserId(String userId);
}
