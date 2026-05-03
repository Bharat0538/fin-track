package com.fintrack.notification.controller;

import com.fintrack.auth.security.CustomUserDetails;
import com.fintrack.common.dto.ApiResponse;
import com.fintrack.notification.entity.UserPreference;
import com.fintrack.notification.repository.UserPreferenceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications/preferences")
@RequiredArgsConstructor
public class NotificationPreferenceController {

    private final UserPreferenceRepository userPreferenceRepository;

    @GetMapping
    public ResponseEntity<ApiResponse<UserPreference>> getPreferences(Authentication authentication) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        UUID userUuid = UUID.fromString(user.getId());
        
        UserPreference preference = userPreferenceRepository.findByUserId(userUuid)
                .orElseGet(() -> {
                    // Create default preferences if they don't exist
                    UserPreference defaultPref = UserPreference.builder()
                            .userId(userUuid)
                            .budgetAlertEmail(true)
                            .budgetAlertPush(true)
                            .expenseApprovalEmail(true)
                            .expenseApprovalPush(true)
                            .invoiceDueEmail(true)
                            .subscriptionAlertPush(true)
                            .recurringDetectedPush(true)
                            .digestFrequency("WEEKLY")
                            .build();
                    return userPreferenceRepository.save(defaultPref);
                });
                
        return ResponseEntity.ok(ApiResponse.success(preference, "Preferences retrieved"));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<UserPreference>> updatePreferences(
            @RequestBody UserPreference updatedPrefs,
            Authentication authentication) {
        
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        UUID userUuid = UUID.fromString(user.getId());
        
        UserPreference preference = userPreferenceRepository.findByUserId(userUuid)
                .orElseGet(() -> UserPreference.builder().userId(userUuid).build());
                
        preference.setBudgetAlertEmail(updatedPrefs.getBudgetAlertEmail());
        preference.setBudgetAlertPush(updatedPrefs.getBudgetAlertPush());
        preference.setExpenseApprovalEmail(updatedPrefs.getExpenseApprovalEmail());
        preference.setExpenseApprovalPush(updatedPrefs.getExpenseApprovalPush());
        preference.setInvoiceDueEmail(updatedPrefs.getInvoiceDueEmail());
        preference.setSubscriptionAlertPush(updatedPrefs.getSubscriptionAlertPush());
        preference.setRecurringDetectedPush(updatedPrefs.getRecurringDetectedPush());
        preference.setDigestFrequency(updatedPrefs.getDigestFrequency());
        
        UserPreference saved = userPreferenceRepository.save(preference);
        
        return ResponseEntity.ok(ApiResponse.success(saved, "Preferences updated"));
    }
}
