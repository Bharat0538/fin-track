package com.fintrack.common.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class SecurityContext {

    public String currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return null;
        }
        // Assuming CustomUserDetails or similar is principal.
        // Different modules have different CustomUserDetails implementations?
        // We'll return getName() or user ID if we can cast it.
        return auth.getName();
    }

    public String currentOrgId() {
        // Needs a generic way to extract orgId depending on the CustomUserDetails
        // implementation.
        return null;
    }

    public boolean hasRole(String role) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null)
            return false;
        return auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals(role) || a.getAuthority().equals("ROLE_" + role));
    }
}
