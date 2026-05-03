package com.fintrack.category.controller;

import com.fintrack.auth.security.CustomUserDetails;
import com.fintrack.category.dto.CategoryRequest;
import com.fintrack.category.dto.CategoryResponse;
import com.fintrack.category.entity.CategoryType;
import com.fintrack.category.entity.OwnerType;
import com.fintrack.category.service.CategoryService;
import com.fintrack.common.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController("fintrackCategoryController")
@RequestMapping("/api/v1/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<CategoryResponse>>> getCategories(
            @RequestParam(required = false) CategoryType type,
            Authentication authentication) {
        
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        boolean isOrg = user.getOrgId() != null;
        UUID ownerId = isOrg ? UUID.fromString(user.getOrgId()) : UUID.fromString(user.getId());
        OwnerType ownerType = isOrg ? OwnerType.ORGANIZATION : OwnerType.USER;

        List<CategoryResponse> categories;
        if (type != null) {
            categories = categoryService.getActiveCategoriesByType(type, ownerId, ownerType);
        } else {
            categories = categoryService.getActiveCategories(ownerId, ownerType);
        }
        
        return ResponseEntity.ok(ApiResponse.success(categories, "Categories retrieved successfully"));
    }

    @GetMapping("/system")
    public ResponseEntity<ApiResponse<List<CategoryResponse>>> getSystemCategories() {
        List<CategoryResponse> categories = categoryService.getSystemCategories();
        return ResponseEntity.ok(ApiResponse.success(categories, "System categories retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CategoryResponse>> createCategory(
            @Valid @RequestBody CategoryRequest request,
            Authentication authentication) {
            
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        boolean isOrg = user.getOrgId() != null;
        UUID ownerId = isOrg ? UUID.fromString(user.getOrgId()) : UUID.fromString(user.getId());
        OwnerType ownerType = isOrg ? OwnerType.ORGANIZATION : OwnerType.USER;

        CategoryResponse response = categoryService.createCategory(ownerId, ownerType, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(response, "Category created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<CategoryResponse>> updateCategory(
            @PathVariable UUID id,
            @Valid @RequestBody CategoryRequest request,
            Authentication authentication) {
            
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        boolean isOrg = user.getOrgId() != null;
        UUID ownerId = isOrg ? UUID.fromString(user.getOrgId()) : UUID.fromString(user.getId());
        OwnerType ownerType = isOrg ? OwnerType.ORGANIZATION : OwnerType.USER;

        CategoryResponse response = categoryService.updateCategory(id, ownerId, ownerType, request);
        return ResponseEntity.ok(ApiResponse.success(response, "Category updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteCategory(
            @PathVariable UUID id,
            Authentication authentication) {
            
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        boolean isOrg = user.getOrgId() != null;
        UUID ownerId = isOrg ? UUID.fromString(user.getOrgId()) : UUID.fromString(user.getId());
        OwnerType ownerType = isOrg ? OwnerType.ORGANIZATION : OwnerType.USER;

        categoryService.deleteCategory(id, ownerId, ownerType);
        return ResponseEntity.ok(ApiResponse.success(null, "Category deleted successfully"));
    }
}
