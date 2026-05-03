package com.fintrack.auth.service;

import com.fintrack.auth.dto.PasswordResetRequest;
import com.fintrack.auth.dto.UserProfileResponse;
import com.fintrack.auth.entity.PasswordResetToken;
import com.fintrack.auth.entity.User;
import com.fintrack.auth.repository.PasswordResetTokenRepository;
import com.fintrack.auth.repository.UserRepository;
import com.fintrack.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordEncoder passwordEncoder;

    public UserProfileResponse getUserProfile(String userId) {
        User user = userRepository.findById(UUID.fromString(userId))
                .orElseThrow(
                        () -> new BusinessException("USER_NOT_FOUND", "User not found", HttpStatus.NOT_FOUND.value()));

        return UserProfileResponse.builder()
                .id(user.getId().toString())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .orgId(user.getOrganization() != null ? user.getOrganization().getId().toString() : null)
                .organizationName(user.getOrganization() != null ? user.getOrganization().getSlug() : null)
                .role(user.getRole() != null ? user.getRole().getName() : null)
                .createdAt(user.getCreatedAt())
                .lastLoginAt(user.getLastLoginAt())
                .build();
    }

    @Transactional
    public void initiatePasswordReset(String email) {
        userRepository.findByEmail(email).ifPresent(user -> {
            // Delete existing tokens for this user
            passwordResetTokenRepository.deleteByUser(user);

            // Create new token
            String token = UUID.randomUUID().toString();
            PasswordResetToken resetToken = PasswordResetToken.builder()
                    .user(user)
                    .token(token)
                    .expiryDate(LocalDateTime.now().plusHours(24))
                    .build();

            passwordResetTokenRepository.save(resetToken);

            // TODO: In a real application, send this token via email
            log.info("Password reset token for user {}: {}", email, token);
        });
    }

    @Transactional
    public void executePasswordReset(PasswordResetRequest request) {
        PasswordResetToken resetToken = passwordResetTokenRepository.findByToken(request.getToken())
                .orElseThrow(() -> new BusinessException("INVALID_TOKEN", "Invalid password reset token",
                        HttpStatus.BAD_REQUEST.value()));

        if (resetToken.getExpiryDate().isBefore(LocalDateTime.now())) {
            passwordResetTokenRepository.delete(resetToken);
            throw new BusinessException("EXPIRED_TOKEN", "Password reset token has expired",
                    HttpStatus.BAD_REQUEST.value());
        }

        User user = resetToken.getUser();
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        // Delete token after successful reset
        passwordResetTokenRepository.delete(resetToken);
        log.info("Password reset successfully for user: {}", user.getEmail());
    }
}
