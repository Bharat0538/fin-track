package com.fintrack.cashflow.service;

import com.fintrack.cashflow.entity.ForecastSnapshot;
import com.fintrack.cashflow.repository.ForecastSnapshotRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;

@Service
@RequiredArgsConstructor
@Slf4j
public class ForecastService {

    private final ForecastSnapshotRepository forecastSnapshotRepository;

    public ForecastSnapshot getForecast(String userId) {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        return forecastSnapshotRepository.findByUserIdAndForecastDate(userId, tomorrow)
                .orElseGet(() -> generateAndSaveForecast(userId, tomorrow));
    }

    public ForecastSnapshot generateAndSaveForecast(String userId, LocalDate forecastDate) {
        log.info("Generating forecast for user: {} for date: {}", userId, forecastDate);
        // Simple mock logic for missing ML integration
        ForecastSnapshot snapshot = ForecastSnapshot.builder()
                .userId(userId)
                .forecastDate(forecastDate)
                .projectedInflow(new BigDecimal("1000.00"))  // Mocked
                .projectedOutflow(new BigDecimal("800.00"))  // Mocked
                .netCashflow(new BigDecimal("200.00"))       // Mocked
                .build();
                
        return forecastSnapshotRepository.save(snapshot);
    }

    @Scheduled(cron = "0 0 2 * * *") // Every day at 2 AM
    public void generateDailyForecasts() {
        log.info("Running daily cash flow forecast generation job");
        // In reality, this would iterate all Active Users and generate forecasts.
    }
}
