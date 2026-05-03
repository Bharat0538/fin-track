package com.fintrack.auth.controller;

import com.fintrack.auth.dto.PasswordResetRequest;
import com.fintrack.auth.dto.UserProfileResponse;
import com.fintrack.auth.security.CustomUserDetails;
import com.fintrack.auth.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/me")
    public ResponseEntity<UserProfileResponse> getCurrentUserProfile(
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(userService.getUserProfile(userDetails.getId()));
    }

    @PostMapping("/password-reset-request")
    public ResponseEntity<Void> requestPasswordReset(@RequestParam String email) {
        userService.initiatePasswordReset(email);
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/password-reset-confirm")
    public ResponseEntity<Void> confirmPasswordReset(@RequestBody PasswordResetRequest request) {
        userService.executePasswordReset(request);
        return ResponseEntity.ok().build();
    }
}
