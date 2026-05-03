package com.fintrack.auth.service;

import com.fintrack.auth.dto.AuthResponse;
import com.fintrack.auth.dto.LoginRequest;
import com.fintrack.auth.dto.RegisterRequest;
import com.fintrack.auth.entity.Organization;
import com.fintrack.auth.entity.RefreshToken;
import com.fintrack.auth.entity.Role;
import com.fintrack.auth.entity.User;
import com.fintrack.auth.entity.UserRole;
import com.fintrack.auth.entity.UserRoleId;
import com.fintrack.auth.repository.OrganizationRepository;
import com.fintrack.auth.repository.RoleRepository;
import com.fintrack.auth.repository.UserRepository;
import com.fintrack.auth.repository.UserRoleRepository;
import com.fintrack.auth.security.JwtTokenProvider;
import com.fintrack.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

        private final AuthenticationManager authenticationManager;
        private final UserRepository userRepository;
        private final OrganizationRepository organizationRepository;
        private final RoleRepository roleRepository;
        private final UserRoleRepository userRoleRepository;
        private final PasswordEncoder passwordEncoder;
        private final JwtTokenProvider tokenProvider;
        private final TokenService tokenService;

        @Transactional
        public AuthResponse registerUser(RegisterRequest signUpRequest) {
                if (userRepository.existsByEmail(signUpRequest.getEmail())) {
                        throw new BusinessException("EMAIL_IN_USE", "Email Address already in use!",
                                        HttpStatus.BAD_REQUEST.value());
                }

                String accountType = signUpRequest.getAccountType() != null
                                ? signUpRequest.getAccountType().trim().toUpperCase()
                                : "INDIVIDUAL";

                if (!"INDIVIDUAL".equals(accountType) && !"ORGANIZATION".equals(accountType)) {
                        throw new BusinessException("INVALID_ACCOUNT_TYPE",
                                        "Account type must be INDIVIDUAL or ORGANIZATION",
                                        HttpStatus.BAD_REQUEST.value());
                }

                if ("ORGANIZATION".equals(accountType)
                                && (signUpRequest.getOrganizationName() == null || signUpRequest.getOrganizationName().isBlank())) {
                        throw new BusinessException("ORG_NAME_REQUIRED",
                                        "Organization name is required for organization accounts",
                                        HttpStatus.BAD_REQUEST.value());
                }

                // 1. Create workspace organization used by downstream services
                String orgName = "ORGANIZATION".equals(accountType)
                                ? signUpRequest.getOrganizationName()
                                : signUpRequest.getFirstName() + "'s Personal Workspace";
                String slug = orgName
                                .toLowerCase()
                                .replaceAll("[^a-z0-9]", "-")
                                + "-" + UUID.randomUUID().toString().substring(0, 6);

                Organization org = Organization.builder()
                                .slug(slug)
                                .billingEmail(signUpRequest.getBillingEmail() != null
                                                ? signUpRequest.getBillingEmail()
                                                : signUpRequest.getEmail())
                                .isActive(true)
                                .createdAt(LocalDateTime.now())
                                .build();
                organizationRepository.save(org);

                // 2. Fetch or create the default ADMIN role
                Role role = roleRepository.findByName("ADMIN")
                                .orElseGet(() -> {
                                        Role adminRole = Role.builder()
                                                        .name("ADMIN")
                                                        .description("Administrator Role")
                                                        .build();
                                        return roleRepository.save(adminRole);
                                });

                // 3. Create User
                User user = User.builder()
                                .organization(org)
                                .firstName(signUpRequest.getFirstName())
                                .lastName(signUpRequest.getLastName())
                                .email(signUpRequest.getEmail())
                                .passwordHash(passwordEncoder.encode(signUpRequest.getPassword()))
                                .userType(accountType)
                                .isActive(true)
                                .createdAt(LocalDateTime.now())
                                .build();
                User savedUser = userRepository.save(user);

                // 4. Assign role via user_roles join table
                UserRoleId userRoleId = new UserRoleId(savedUser.getId(), role.getId(), org.getId());
                UserRole userRole = UserRole.builder()
                                .id(userRoleId)
                                .user(savedUser)
                                .role(role)
                                .organization(org)
                                .assignedAt(LocalDateTime.now())
                                .build();
                userRoleRepository.save(userRole);

                // 5. Authenticate & generate tokens right after registration
                return authenticateAndGenerateTokens(signUpRequest.getEmail(), signUpRequest.getPassword());
        }

        @Transactional
        public AuthResponse authenticate(LoginRequest loginRequest) {
                return authenticateAndGenerateTokens(loginRequest.getEmail(), loginRequest.getPassword());
        }

        private AuthResponse authenticateAndGenerateTokens(String email, String password) {
                Authentication authentication = authenticationManager.authenticate(
                                new UsernamePasswordAuthenticationToken(email, password));

                SecurityContextHolder.getContext().setAuthentication(authentication);

                String jwt = tokenProvider.generateToken(authentication);

                // Update last login
                User user = userRepository.findByEmail(email).orElseThrow();
                user.setLastLoginAt(LocalDateTime.now());
                userRepository.save(user);

                // Generate refresh token
                RefreshToken refreshToken = tokenService.createRefreshToken(user.getId());

                String roleName = authentication.getAuthorities().stream()
                                .findFirst()
                                .map(auth -> auth.getAuthority().replace("ROLE_", ""))
                                .orElse("USER");

                AuthResponse.UserDto userDto = AuthResponse.UserDto.builder()
                                .id(user.getId().toString())
                                .email(user.getEmail())
                                .firstName(user.getFirstName())
                                .lastName(user.getLastName())
                                .orgId(user.getOrganization().getId().toString())
                                .role(roleName)
                                .accountType(user.getUserType())
                                .build();

                return AuthResponse.builder()
                                .accessToken(jwt)
                                .refreshToken(refreshToken.getTokenHash())
                                .tokenType("Bearer")
                                .user(userDto)
                                .build();
        }

        public void logout(String refreshToken) {
                tokenService.getRefreshToken(refreshToken).ifPresent(token -> {
                        tokenService.deleteByUserId(token.getUser().getId());
                });
        }
}
