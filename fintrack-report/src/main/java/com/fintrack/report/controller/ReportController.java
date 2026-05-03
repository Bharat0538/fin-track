package com.fintrack.report.controller;

import com.fintrack.auth.security.CustomUserDetails;
import com.fintrack.common.dto.ApiResponse;
import com.fintrack.report.dto.FinancialSummaryResponse;
import com.fintrack.report.dto.SpendingAnalyticsResponse;
import com.fintrack.report.dto.SpendingReportResponse;
import com.fintrack.report.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<FinancialSummaryResponse>> getSummary(Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        FinancialSummaryResponse summary = reportService.getSummary(user.getId());
        return ResponseEntity.ok(ApiResponse.success(summary, "Financial summary retrieved successfully"));
    }

    @GetMapping("/spending")
    public ResponseEntity<ApiResponse<SpendingReportResponse>> getSpendingBreakdown(Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        SpendingReportResponse report = reportService.getSpendingBreakdown(user.getId());
        return ResponseEntity.ok(ApiResponse.success(report, "Spending report retrieved successfully"));
    }

    @GetMapping("/personal-analytics")
    public ResponseEntity<ApiResponse<SpendingAnalyticsResponse>> getPersonalAnalytics(Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        SpendingAnalyticsResponse analytics = reportService.getPersonalAnalytics(user.getId());
        return ResponseEntity.ok(ApiResponse.success(analytics, "Personal analytics retrieved successfully"));
    }

    @GetMapping("/expense-analytics")
    public ResponseEntity<ApiResponse<SpendingAnalyticsResponse>> getExpenseAnalytics(Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        SpendingAnalyticsResponse analytics = reportService.getExpenseAnalytics(user.getId());
        return ResponseEntity.ok(ApiResponse.success(analytics, "Expense analytics retrieved successfully"));
    }
}
