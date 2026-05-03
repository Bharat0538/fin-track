package com.fintrack.subscription.controller;

import com.fintrack.auth.security.CustomUserDetails;
import com.fintrack.common.dto.ApiResponse;
import com.fintrack.subscription.dto.SubscriptionRequest;
import com.fintrack.subscription.dto.SubscriptionResponse;
import com.fintrack.subscription.service.SubscriptionDetectionService;
import com.fintrack.subscription.service.SubscriptionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/subscriptions")
@RequiredArgsConstructor
public class SubscriptionController {

    private final SubscriptionService subscriptionService;
    private final SubscriptionDetectionService subscriptionDetectionService;

    @PostMapping
    public ResponseEntity<ApiResponse<SubscriptionResponse>> createSubscription(
            @Valid @RequestBody SubscriptionRequest request,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        SubscriptionResponse response = subscriptionService.createSubscription(user.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(response, "Subscription created successfully"));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<SubscriptionResponse>>> getUserSubscriptions(
            @RequestParam(required = false, defaultValue = "ALL") String status,
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "20") int size,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        PageRequest pageRequest = PageRequest.of(page, size);
        Page<SubscriptionResponse> subPage = subscriptionService.getUserSubscriptions(user.getId(), status, pageRequest);
        
        ApiResponse.PaginationMeta pagination = ApiResponse.PaginationMeta.builder()
                .currentPage(subPage.getNumber())
                .totalPages(subPage.getTotalPages())
                .totalElements(subPage.getTotalElements())
                .size(subPage.getSize())
                .hasNext(subPage.hasNext())
                .build();

        return ResponseEntity.ok(ApiResponse.success(subPage.getContent(), "User subscriptions retrieved successfully", pagination));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<SubscriptionResponse>> getSubscription(
            @PathVariable String id,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        SubscriptionResponse response = subscriptionService.getSubscriptionById(id, user.getId());
        return ResponseEntity.ok(ApiResponse.success(response, "Subscription details retrieved successfully"));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<SubscriptionResponse>> updateStatus(
            @PathVariable String id,
            @RequestParam String status,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        SubscriptionResponse response = subscriptionService.updateStatus(id, user.getId(), status);
        return ResponseEntity.ok(ApiResponse.success(response, "Subscription status updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteSubscription(
            @PathVariable String id,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        subscriptionService.deleteSubscription(id, user.getId());
        return ResponseEntity.ok(ApiResponse.success(null, "Subscription deleted successfully"));
    }

    @PostMapping("/detect")
    public ResponseEntity<ApiResponse<Void>> detectSubscriptions() {
        subscriptionDetectionService.detectSubscriptions();
        return ResponseEntity.ok(ApiResponse.success(null, "Subscription detection completed successfully"));
    }
}
