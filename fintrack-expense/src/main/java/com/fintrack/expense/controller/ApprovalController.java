package com.fintrack.expense.controller;

import com.fintrack.common.dto.ApiResponse;
import com.fintrack.expense.dto.ApprovalActionRequest;
import com.fintrack.expense.service.ApprovalWorkflowService;
import com.fintrack.auth.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/expenses")
@RequiredArgsConstructor
public class ApprovalController {

    private final ApprovalWorkflowService approvalWorkflowService;

    @PatchMapping("/{id}/approve")
    public ResponseEntity<ApiResponse<Void>> approveOrRejectExpense(
            @PathVariable String id,
            @Valid @RequestBody ApprovalActionRequest request,
            Authentication authentication) {
        
        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
        String approverId = userDetails.getId();
        
        approvalWorkflowService.processApproval(id, approverId, request);
        
        String message = "Expense " + request.getAction().toLowerCase() + "d successfully";
        return ResponseEntity.ok(ApiResponse.success(null, message));
    }
}
