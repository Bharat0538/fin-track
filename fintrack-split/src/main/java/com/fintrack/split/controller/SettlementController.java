package com.fintrack.split.controller;

import com.fintrack.auth.security.CustomUserDetails;
import com.fintrack.common.dto.ApiResponse;
import com.fintrack.split.dto.DebtSummaryResponse;
import com.fintrack.split.dto.SettlementRequest;
import com.fintrack.split.dto.SettlementResponse;
import com.fintrack.split.service.SettlementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/groups/{groupId}")
@RequiredArgsConstructor
public class SettlementController {

    private final SettlementService settlementService;

    @PostMapping("/settle")
    public ResponseEntity<ApiResponse<SettlementResponse>> settleDebt(
            @PathVariable String groupId,
            @Valid @RequestBody SettlementRequest request,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        SettlementResponse response = settlementService.createSettlement(user.getId(), groupId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(response, "Settlement recorded successfully"));
    }

    @GetMapping("/debt-summary")
    public ResponseEntity<ApiResponse<DebtSummaryResponse>> getDebtSummary(
            @PathVariable String groupId,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        DebtSummaryResponse summary = settlementService.getDebtSummary(groupId, user.getId());
        return ResponseEntity.ok(ApiResponse.success(summary, "Debt summary retrieved successfully"));
    }
}
