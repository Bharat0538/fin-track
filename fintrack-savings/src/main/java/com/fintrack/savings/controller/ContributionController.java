package com.fintrack.savings.controller;

import com.fintrack.auth.security.CustomUserDetails;
import com.fintrack.common.dto.ApiResponse;
import com.fintrack.savings.dto.ContributionRequest;
import com.fintrack.savings.dto.ContributionResponse;
import com.fintrack.savings.service.ContributionService;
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
@RequestMapping("/api/v1/savings-goals/{goalId}/contributions")
@RequiredArgsConstructor
public class ContributionController {

    private final ContributionService contributionService;

    @PostMapping
    public ResponseEntity<ApiResponse<ContributionResponse>> addContribution(
            @PathVariable String goalId,
            @Valid @RequestBody ContributionRequest request,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        ContributionResponse response = contributionService.addContribution(user.getId(), goalId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(response, "Contribution added successfully"));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<ContributionResponse>>> getContributions(
            @PathVariable String goalId,
            @PageableDefault(size = 50) Pageable pageable,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        Page<ContributionResponse> contributions = contributionService.getContributionsForGoal(user.getId(), goalId, pageable);
        return ResponseEntity.ok(ApiResponse.success(contributions, "Contributions retrieved successfully"));
    }

    @DeleteMapping("/{contributionId}")
    public ResponseEntity<ApiResponse<Void>> removeContribution(
            @PathVariable String goalId,
            @PathVariable String contributionId,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        contributionService.removeContribution(user.getId(), goalId, contributionId);
        return ResponseEntity.ok(ApiResponse.success(null, "Contribution removed successfully"));
    }
}
