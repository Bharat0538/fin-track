package com.fintrack.savings.controller;

import com.fintrack.auth.security.CustomUserDetails;
import com.fintrack.common.dto.ApiResponse;
import com.fintrack.savings.dto.SavingsGoalRequest;
import com.fintrack.savings.dto.SavingsGoalResponse;
import com.fintrack.savings.service.SavingsGoalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/savings-goals")
@RequiredArgsConstructor
public class SavingsGoalController {

    private final SavingsGoalService savingsGoalService;

    @PostMapping
    public ResponseEntity<ApiResponse<SavingsGoalResponse>> createGoal(
            @Valid @RequestBody SavingsGoalRequest request,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        SavingsGoalResponse response = savingsGoalService.createGoal(user.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(response, "Savings goal created successfully"));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<SavingsGoalResponse>>> getGoals(
            @PageableDefault(size = 20) Pageable pageable,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        Page<SavingsGoalResponse> goals = savingsGoalService.getGoals(user.getId(), pageable);
        return ResponseEntity.ok(ApiResponse.success(goals, "Savings goals retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<SavingsGoalResponse>> getGoal(
            @PathVariable String id,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        SavingsGoalResponse response = savingsGoalService.getGoalById(id, user.getId());
        return ResponseEntity.ok(ApiResponse.success(response, "Savings goal retrieved successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<SavingsGoalResponse>> updateGoal(
            @PathVariable String id,
            @Valid @RequestBody SavingsGoalRequest request,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        SavingsGoalResponse response = savingsGoalService.updateGoal(id, user.getId(), request);
        return ResponseEntity.ok(ApiResponse.success(response, "Savings goal updated successfully"));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<SavingsGoalResponse>> updateGoalStatus(
            @PathVariable String id,
            @RequestParam String status,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        SavingsGoalResponse response = savingsGoalService.updateStatus(id, user.getId(), status);
        return ResponseEntity.ok(ApiResponse.success(response, "Savings goal status updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteGoal(
            @PathVariable String id,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        savingsGoalService.deleteGoal(id, user.getId());
        return ResponseEntity.ok(ApiResponse.success(null, "Savings goal deleted successfully"));
    }
}
