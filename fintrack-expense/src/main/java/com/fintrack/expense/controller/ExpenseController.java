package com.fintrack.expense.controller;

import com.fintrack.common.dto.ApiResponse;
import com.fintrack.expense.dto.ExpenseRequest;
import com.fintrack.expense.dto.ExpenseResponse;
import com.fintrack.expense.service.ExpenseService;
import com.fintrack.auth.security.CustomUserDetails;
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
@RequestMapping("/api/v1/expenses")
@RequiredArgsConstructor
public class ExpenseController {

    private final ExpenseService expenseService;

    @PostMapping
    public ResponseEntity<ApiResponse<ExpenseResponse>> submitExpense(
            @Valid @RequestBody ExpenseRequest request,
            Authentication authentication) {

        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
        String userId = userDetails.getId();
        String orgId = userDetails.getOrgId();

        ExpenseResponse response = expenseService.submitExpense(orgId, userId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(response, "Expense submitted successfully"));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<ExpenseResponse>>> getUserExpenses(
            @PageableDefault(size = 20) Pageable pageable,
            Authentication authentication) {
        
        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
        String userId = userDetails.getId();
        Page<ExpenseResponse> responses = expenseService.getExpensesForUser(userId, pageable);
        
        return ResponseEntity.ok(ApiResponse.success(responses, "Expenses retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ExpenseResponse>> getExpense(
            @PathVariable String id,
            Authentication authentication) {
        
        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
        String userId = userDetails.getId();
        ExpenseResponse response = expenseService.getExpenseById(id, userId);

        return ResponseEntity.ok(ApiResponse.success(response, "Expense retrieved successfully"));
    }
}
