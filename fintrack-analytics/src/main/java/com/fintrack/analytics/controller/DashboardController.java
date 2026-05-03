package com.fintrack.analytics.controller;

import com.fintrack.auth.security.CustomUserDetails;
import com.fintrack.common.dto.ApiResponse;
import com.fintrack.analytics.dto.IndividualDashboardResponse;
import com.fintrack.analytics.dto.OrgDashboardResponse;
import com.fintrack.analytics.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
public class DashboardController {
    
    private final DashboardService dashboardService;

    @GetMapping("/individual")
    public ResponseEntity<ApiResponse<IndividualDashboardResponse>> getIndividualDashboard(
            @RequestParam(required = false) String month,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        IndividualDashboardResponse response = dashboardService.getIndividualDashboard(user.getId(), month);
        return ResponseEntity.ok(ApiResponse.success(response, "Individual dashboard retrieved successfully"));
    }

    @GetMapping("/organization")
    public ResponseEntity<ApiResponse<OrgDashboardResponse>> getOrganizationDashboard(
            @RequestParam(required = false) String month,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        OrgDashboardResponse response = dashboardService.getOrganizationDashboard(user.getOrgId(), month);
        return ResponseEntity.ok(ApiResponse.success(response, "Organization dashboard retrieved successfully"));
    }
}
