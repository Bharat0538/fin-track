package com.fintrack.tax.controller;

import com.fintrack.auth.security.CustomUserDetails;
import com.fintrack.common.dto.ApiResponse;
import com.fintrack.tax.dto.DeductionRequest;
import com.fintrack.tax.dto.DeductionResponse;
import com.fintrack.tax.service.DeductionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/tax-years/{taxYearId}/deductions")
@RequiredArgsConstructor
public class DeductionController {

    private final DeductionService deductionService;

    @PostMapping
    public ResponseEntity<ApiResponse<DeductionResponse>> addDeduction(
            @PathVariable String taxYearId,
            @Valid @RequestBody DeductionRequest request,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        DeductionResponse response = deductionService.addDeduction(user.getId(), taxYearId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(response, "Deduction added successfully"));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<DeductionResponse>>> getDeductions(
            @PathVariable String taxYearId,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        List<DeductionResponse> deductions = deductionService.getTaxYearDeductions(user.getId(), taxYearId);
        return ResponseEntity.ok(ApiResponse.success(deductions, "Deductions retrieved successfully"));
    }

    @PatchMapping("/{deductionId}/verify")
    public ResponseEntity<ApiResponse<DeductionResponse>> verifyDeduction(
            @PathVariable String taxYearId,
            @PathVariable String deductionId,
            @RequestParam Boolean isVerified,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        DeductionResponse response = deductionService.verifyDeduction(user.getId(), deductionId, isVerified);
        return ResponseEntity.ok(ApiResponse.success(response, "Deduction verification status updated"));
    }

    @DeleteMapping("/{deductionId}")
    public ResponseEntity<ApiResponse<Void>> deleteDeduction(
            @PathVariable String taxYearId,
            @PathVariable String deductionId,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        deductionService.deleteDeduction(user.getId(), deductionId);
        return ResponseEntity.ok(ApiResponse.success(null, "Deduction deleted successfully"));
    }
}
