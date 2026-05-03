package com.fintrack.cashflow.controller;

import com.fintrack.auth.security.CustomUserDetails;
import com.fintrack.cashflow.dto.CashflowReportResponse;
import com.fintrack.cashflow.service.CashflowService;
import com.fintrack.common.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/cashflow")
@RequiredArgsConstructor
public class CashflowController {

    private final CashflowService cashflowService;

    @GetMapping("/trends")
    public ResponseEntity<ApiResponse<CashflowReportResponse>> getTrends(Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        CashflowReportResponse response = cashflowService.getTrends(user.getId());
        return ResponseEntity.ok(ApiResponse.success(response, "Cashflow report retrieved successfully"));
    }
}
