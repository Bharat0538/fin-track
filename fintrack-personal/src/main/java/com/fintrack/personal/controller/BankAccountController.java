package com.fintrack.personal.controller;

import com.fintrack.auth.security.CustomUserDetails;
import com.fintrack.common.dto.ApiResponse;
import com.fintrack.personal.dto.BankAccountRequest;
import com.fintrack.personal.dto.BankAccountResponse;
import com.fintrack.personal.service.BankAccountService;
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
@RequestMapping("/api/v1/bank-accounts")
@RequiredArgsConstructor
public class BankAccountController {

    private final BankAccountService accountService;

    @PostMapping
    public ResponseEntity<ApiResponse<BankAccountResponse>> createAccount(
            @Valid @RequestBody BankAccountRequest request,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        BankAccountResponse response = accountService.createAccount(user.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(response, "Bank account created successfully"));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<BankAccountResponse>>> getAccounts(
            @PageableDefault(size = 20) Pageable pageable,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        Page<BankAccountResponse> accounts = accountService.getAccounts(user.getId(), pageable);
        return ResponseEntity.ok(ApiResponse.success(accounts, "Bank accounts retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BankAccountResponse>> getAccount(
            @PathVariable String id,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        BankAccountResponse response = accountService.getAccountById(id, user.getId());
        return ResponseEntity.ok(ApiResponse.success(response, "Bank account retrieved successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<BankAccountResponse>> updateAccount(
            @PathVariable String id,
            @Valid @RequestBody BankAccountRequest request,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        BankAccountResponse response = accountService.updateAccount(id, user.getId(), request);
        return ResponseEntity.ok(ApiResponse.success(response, "Bank account updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteAccount(
            @PathVariable String id,
            Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        accountService.deleteAccount(id, user.getId());
        return ResponseEntity.ok(ApiResponse.success(null, "Bank account deleted successfully"));
    }
}
