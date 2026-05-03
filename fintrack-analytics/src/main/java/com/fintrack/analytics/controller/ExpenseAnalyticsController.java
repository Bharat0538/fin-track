package com.fintrack.analytics.controller;

import com.fintrack.auth.security.CustomUserDetails;
import com.fintrack.common.dto.ApiResponse;
import com.fintrack.analytics.dto.CategoryBreakdownResponse;
import com.fintrack.analytics.dto.MonthlyTrendResponse;
import com.fintrack.analytics.service.ExpenseAnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/analytics/expenses")
@RequiredArgsConstructor
public class ExpenseAnalyticsController {

    private final ExpenseAnalyticsService analyticsService;

    @GetMapping("/categories")
    public ResponseEntity<ApiResponse<List<CategoryBreakdownResponse>>> getCategoryBreakdown(
            @RequestParam(required = false) String month,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        List<CategoryBreakdownResponse> response = analyticsService.getCategoryBreakdown(user.getId(), month);
        return ResponseEntity.ok(ApiResponse.success(response, "Category breakdown retrieved successfully"));
    }

    @GetMapping("/trends")
    public ResponseEntity<ApiResponse<List<MonthlyTrendResponse>>> getMonthlyTrends(
            @RequestParam(defaultValue = "6") int months,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        List<MonthlyTrendResponse> response = analyticsService.getMonthlyTrends(user.getId(), months);
        return ResponseEntity.ok(ApiResponse.success(response, "Monthly trends retrieved successfully"));
    }
}
