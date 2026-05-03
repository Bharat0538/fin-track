package com.fintrack.split.controller;

import com.fintrack.auth.security.CustomUserDetails;
import com.fintrack.common.dto.ApiResponse;
import com.fintrack.split.dto.SplitExpenseRequest;
import com.fintrack.split.dto.SplitExpenseResponse;
import com.fintrack.split.service.SplitExpenseService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/groups/{groupId}/expenses")
@RequiredArgsConstructor
public class SplitExpenseController {

    private final SplitExpenseService splitExpenseService;

    @PostMapping
    public ResponseEntity<ApiResponse<SplitExpenseResponse>> createExpense(
            @PathVariable String groupId,
            @Valid @RequestBody SplitExpenseRequest request,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        SplitExpenseResponse response = splitExpenseService.createSplitExpense(user.getId(), groupId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(response, "Expense logged and split successfully"));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<SplitExpenseResponse>>> getGroupExpenses(
            @PathVariable String groupId,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        List<SplitExpenseResponse> expenses = splitExpenseService.getGroupExpenses(groupId, user.getId());
        return ResponseEntity.ok(ApiResponse.success(expenses, "Group expenses retrieved successfully"));
    }
}
