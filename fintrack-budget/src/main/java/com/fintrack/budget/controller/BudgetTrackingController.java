package com.fintrack.budget.controller;

import com.fintrack.auth.security.CustomUserDetails;
import com.fintrack.budget.dto.ActualAmountUpdateRequest;
import com.fintrack.budget.dto.BudgetLineItemResponse;
import com.fintrack.budget.dto.BudgetSnapshotResponse;
import com.fintrack.budget.service.BudgetTrackingService;
import com.fintrack.common.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/budgets/{id}")
@RequiredArgsConstructor
public class BudgetTrackingController {

    private final BudgetTrackingService trackingService;

    @PatchMapping("/line-items/{category}/actual")
    public ResponseEntity<ApiResponse<BudgetLineItemResponse>> updateActualAmount(
            @PathVariable String id,
            @PathVariable String category,
            @RequestBody ActualAmountUpdateRequest request,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        BudgetLineItemResponse response = trackingService.updateActualAmount(
                id, user.getId(), user.getOrgId(), category, request);
        return ResponseEntity.ok(ApiResponse.success(response, "Actual amount updated successfully"));
    }

    @PostMapping("/snapshots")
    public ResponseEntity<ApiResponse<BudgetSnapshotResponse>> takeSnapshot(
            @PathVariable String id,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        BudgetSnapshotResponse response = trackingService.takeSnapshot(id, user.getId(), user.getOrgId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(response, "Budget snapshot created successfully"));
    }

    @GetMapping("/snapshots")
    public ResponseEntity<ApiResponse<List<BudgetSnapshotResponse>>> getSnapshots(
            @PathVariable String id,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        List<BudgetSnapshotResponse> snapshots = trackingService.getSnapshots(id, user.getId(), user.getOrgId());
        return ResponseEntity.ok(ApiResponse.success(snapshots, "Budget snapshots retrieved successfully"));
    }
}
