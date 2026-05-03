package com.fintrack.vendor.controller;

import com.fintrack.auth.security.CustomUserDetails;
import com.fintrack.common.dto.ApiResponse;
import com.fintrack.vendor.dto.VendorRequest;
import com.fintrack.vendor.dto.VendorResponse;
import com.fintrack.vendor.service.VendorService;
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
@RequestMapping("/api/v1/vendors")
@RequiredArgsConstructor
public class VendorController {

    private final VendorService vendorService;

    @PostMapping
    public ResponseEntity<ApiResponse<VendorResponse>> createVendor(
            @Valid @RequestBody VendorRequest request,
            Authentication authentication) {
        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
        VendorResponse response = vendorService.createVendor(userDetails.getOrgId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(response, "Vendor created successfully"));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<VendorResponse>>> getVendors(
            @PageableDefault(size = 20) Pageable pageable,
            Authentication authentication) {
        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
        Page<VendorResponse> response = vendorService.getVendors(userDetails.getOrgId(), pageable);
        return ResponseEntity.ok(ApiResponse.success(response, "Vendors retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<VendorResponse>> getVendor(
            @PathVariable String id,
            Authentication authentication) {
        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
        VendorResponse response = vendorService.getVendorById(id, userDetails.getOrgId());
        return ResponseEntity.ok(ApiResponse.success(response, "Vendor retrieved successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<VendorResponse>> updateVendor(
            @PathVariable String id,
            @Valid @RequestBody VendorRequest request,
            Authentication authentication) {
        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
        VendorResponse response = vendorService.updateVendor(id, userDetails.getOrgId(), request);
        return ResponseEntity.ok(ApiResponse.success(response, "Vendor updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteVendor(
            @PathVariable String id,
            Authentication authentication) {
        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
        vendorService.deleteVendor(id, userDetails.getOrgId());
        return ResponseEntity.ok(ApiResponse.success(null, "Vendor deactivated successfully"));
    }
}
