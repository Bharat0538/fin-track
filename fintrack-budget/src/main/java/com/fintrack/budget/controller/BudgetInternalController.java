package com.fintrack.budget.controller;

import com.fintrack.budget.entity.BudgetDailyActual;
import com.fintrack.budget.repository.BudgetDailyActualRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/budgets/internal")
@RequiredArgsConstructor
public class BudgetInternalController {

    private final BudgetDailyActualRepository dailyActualRepository;

    @GetMapping("/{id}/daily-actuals")
    public ResponseEntity<List<BudgetDailyActual>> getDailyActuals(@PathVariable String id) {
        // Expose raw actuals for the analytics module to aggregate
        return ResponseEntity.ok(dailyActualRepository.findByBudgetIdOrderByDateAsc(UUID.fromString(id)));
    }
}
