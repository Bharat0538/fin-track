package com.fintrack.budget.controller;

import com.fintrack.auth.security.CustomUserDetails;
import com.fintrack.budget.dto.DepartmentRequest;
import com.fintrack.budget.dto.DepartmentResponse;
import com.fintrack.budget.service.DepartmentService;
import com.fintrack.common.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/departments")
@RequiredArgsConstructor
public class DepartmentController {

    private final DepartmentService departmentService;

    @PostMapping
    public ResponseEntity<ApiResponse<DepartmentResponse>> createDepartment(
            @Valid @RequestBody DepartmentRequest request,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        checkOrganizationUser(user);
        
        DepartmentResponse response = departmentService.createDepartment(user.getOrgId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(response, "Department created successfully"));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<DepartmentResponse>>> getDepartments(Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        checkOrganizationUser(user);
        
        List<DepartmentResponse> departments = departmentService.getDepartments(user.getOrgId());
        return ResponseEntity.ok(ApiResponse.success(departments, "Departments retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<DepartmentResponse>> getDepartment(
            @PathVariable String id,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        checkOrganizationUser(user);
        
        DepartmentResponse response = departmentService.getDepartmentById(id, user.getOrgId());
        return ResponseEntity.ok(ApiResponse.success(response, "Department retrieved successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<DepartmentResponse>> updateDepartment(
            @PathVariable String id,
            @Valid @RequestBody DepartmentRequest request,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        checkOrganizationUser(user);
        
        DepartmentResponse response = departmentService.updateDepartment(id, user.getOrgId(), request);
        return ResponseEntity.ok(ApiResponse.success(response, "Department updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteDepartment(
            @PathVariable String id,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        checkOrganizationUser(user);
        
        departmentService.deleteDepartment(id, user.getOrgId());
        return ResponseEntity.ok(ApiResponse.success(null, "Department deleted successfully"));
    }
    
    private void checkOrganizationUser(CustomUserDetails user) {
        if (user.getOrgId() == null || user.getOrgId().isBlank()) {
            throw new com.fintrack.common.exception.BusinessException("FORBIDDEN", "Only organization users can manage departments");
        }
    }
}
