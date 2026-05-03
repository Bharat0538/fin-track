package com.fintrack.cashflow.repository;

import com.fintrack.cashflow.entity.ForecastSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

public interface ForecastSnapshotRepository extends JpaRepository<ForecastSnapshot, String> {
    Optional<ForecastSnapshot> findByUserIdAndForecastDate(String userId, LocalDate forecastDate);
}
