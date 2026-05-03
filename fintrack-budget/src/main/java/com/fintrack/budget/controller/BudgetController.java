package com.fintrack.budget.controller;

import com.fintrack.auth.security.CustomUserDetails;
import com.fintrack.budget.dto.BudgetRequest;
import com.fintrack.budget.dto.BudgetResponse;
import com.fintrack.budget.service.BudgetService;
import com.fintrack.common.dto.ApiResponse;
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
@RequestMapping("/api/v1/budgets")
@RequiredArgsConstructor
public class BudgetController {

    private final BudgetService budgetService;

    @PostMapping
    public ResponseEntity<ApiResponse<BudgetResponse>> createBudget(
            @Valid @RequestBody BudgetRequest request,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        BudgetResponse response = budgetService.createBudget(user.getId(), user.getOrgId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(response, "Budget created successfully"));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<BudgetResponse>>> getBudgets(
            @PageableDefault(size = 20) Pageable pageable,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        Page<BudgetResponse> budgets = budgetService.getBudgets(user.getId(), user.getOrgId(), pageable);
        return ResponseEntity.ok(ApiResponse.success(budgets, "Budgets retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BudgetResponse>> getBudget(
            @PathVariable String id,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        BudgetResponse response = budgetService.getBudgetById(id, user.getId(), user.getOrgId());
        return ResponseEntity.ok(ApiResponse.success(response, "Budget retrieved successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<BudgetResponse>> updateBudget(
            @PathVariable String id,
            @Valid @RequestBody BudgetRequest request,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        BudgetResponse response = budgetService.updateBudget(id, user.getId(), user.getOrgId(), request);
        return ResponseEntity.ok(ApiResponse.success(response, "Budget updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteBudget(
            @PathVariable String id,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        budgetService.deleteBudget(id, user.getId(), user.getOrgId());
        return ResponseEntity.ok(ApiResponse.success(null, "Budget deleted successfully"));
    }
}
