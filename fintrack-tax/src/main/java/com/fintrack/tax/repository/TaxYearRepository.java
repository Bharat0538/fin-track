package com.fintrack.tax.repository;

import com.fintrack.tax.entity.TaxYear;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TaxYearRepository extends JpaRepository<TaxYear, String> {
    Optional<TaxYear> findByUserIdAndYear(String userId, Integer year);
    List<TaxYear> findByUserId(String userId);
}
