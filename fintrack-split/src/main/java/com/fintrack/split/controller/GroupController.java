package com.fintrack.split.controller;

import com.fintrack.auth.security.CustomUserDetails;
import com.fintrack.common.dto.ApiResponse;
import com.fintrack.split.dto.GroupRequest;
import com.fintrack.split.dto.GroupResponse;
import com.fintrack.split.service.GroupService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/groups")
@RequiredArgsConstructor
public class GroupController {

    private final GroupService groupService;

    @PostMapping
    public ResponseEntity<ApiResponse<GroupResponse>> createGroup(
            @Valid @RequestBody GroupRequest request,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        GroupResponse response = groupService.createGroup(user.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(response, "Group created successfully"));
    }

    @PostMapping("/join")
    public ResponseEntity<ApiResponse<GroupResponse>> joinGroup(
            @RequestParam String inviteCode,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        GroupResponse response = groupService.joinGroup(user.getId(), inviteCode);
        return ResponseEntity.ok(ApiResponse.success(response, "Joined group successfully"));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<GroupResponse>>> getUserGroups(
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        List<GroupResponse> groups = groupService.getUserGroups(user.getId());
        return ResponseEntity.ok(ApiResponse.success(groups, "User groups retrieved successfully"));
    }

    @GetMapping("/{groupId}")
    public ResponseEntity<ApiResponse<GroupResponse>> getGroupDetails(
            @PathVariable String groupId,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        GroupResponse response = groupService.getGroupDetails(groupId, user.getId());
        return ResponseEntity.ok(ApiResponse.success(response, "Group details retrieved successfully"));
    }
}
