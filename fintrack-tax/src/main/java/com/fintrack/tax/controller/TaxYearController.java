package com.fintrack.tax.controller;

import com.fintrack.auth.security.CustomUserDetails;
import com.fintrack.common.dto.ApiResponse;
import com.fintrack.tax.dto.TaxYearRequest;
import com.fintrack.tax.dto.TaxYearResponse;
import com.fintrack.tax.service.TaxYearService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/tax-years")
@RequiredArgsConstructor
public class TaxYearController {

    private final TaxYearService taxYearService;

    @PostMapping
    public ResponseEntity<ApiResponse<TaxYearResponse>> createTaxYear(
            @Valid @RequestBody TaxYearRequest request,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        TaxYearResponse response = taxYearService.createTaxYear(user.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(response, "Tax year created successfully"));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<TaxYearResponse>>> getUserTaxYears(
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        List<TaxYearResponse> taxYears = taxYearService.getUserTaxYears(user.getId());
        return ResponseEntity.ok(ApiResponse.success(taxYears, "User tax years retrieved successfully"));
    }

    @GetMapping("/{taxYearId}")
    public ResponseEntity<ApiResponse<TaxYearResponse>> getTaxYear(
            @PathVariable String taxYearId,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        TaxYearResponse response = taxYearService.getTaxYearById(taxYearId, user.getId());
        return ResponseEntity.ok(ApiResponse.success(response, "Tax year details retrieved successfully"));
    }

    @PatchMapping("/{taxYearId}/status")
    public ResponseEntity<ApiResponse<TaxYearResponse>> updateStatus(
            @PathVariable String taxYearId,
            @RequestParam String status,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        TaxYearResponse response = taxYearService.updateTaxYearStatus(taxYearId, user.getId(), status);
        return ResponseEntity.ok(ApiResponse.success(response, "Tax year status updated successfully"));
    }
}
