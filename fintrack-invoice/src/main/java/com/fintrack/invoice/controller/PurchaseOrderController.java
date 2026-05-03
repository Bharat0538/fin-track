package com.fintrack.invoice.controller;

import com.fintrack.auth.security.CustomUserDetails;
import com.fintrack.common.dto.ApiResponse;
import com.fintrack.invoice.dto.PurchaseOrderRequest;
import com.fintrack.invoice.dto.PurchaseOrderResponse;
import com.fintrack.invoice.service.PurchaseOrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/purchase-orders")
@RequiredArgsConstructor
public class PurchaseOrderController {

    private final PurchaseOrderService purchaseOrderService;

    @PostMapping
    public ResponseEntity<ApiResponse<PurchaseOrderResponse>> createPurchaseOrder(
            @Valid @RequestBody PurchaseOrderRequest request,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        PurchaseOrderResponse response = purchaseOrderService.createPurchaseOrder(
                user.getOrgId(), user.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(response, "Purchase order created successfully"));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<PurchaseOrderResponse>>> getPurchaseOrders(
            @PageableDefault(size = 20) Pageable pageable,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        Page<PurchaseOrderResponse> orders = purchaseOrderService.getPurchaseOrders(user.getOrgId(), pageable);
        return ResponseEntity.ok(ApiResponse.success(orders, "Purchase orders retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<PurchaseOrderResponse>> getPurchaseOrder(
            @PathVariable String id,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        PurchaseOrderResponse response = purchaseOrderService.getPurchaseOrderById(id, user.getOrgId());
        return ResponseEntity.ok(ApiResponse.success(response, "Purchase order retrieved successfully"));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<PurchaseOrderResponse>> updateStatus(
            @PathVariable String id,
            @RequestBody Map<String, String> body,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        String newStatus = body.get("status");
        PurchaseOrderResponse response = purchaseOrderService.updateStatus(id, user.getOrgId(), newStatus);
        return ResponseEntity.ok(ApiResponse.success(response, "Purchase order status updated"));
    }
}
