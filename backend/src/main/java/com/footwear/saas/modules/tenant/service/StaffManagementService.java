package com.footwear.saas.modules.tenant.service;

import com.footwear.saas.common.exception.ResourceConflictException;
import com.footwear.saas.common.exception.ResourceNotFoundException;
import com.footwear.saas.modules.auth.dto.AuthResponse;
import com.footwear.saas.modules.auth.dto.UserSummaryDto;
import com.footwear.saas.modules.auth.entity.RefreshToken;
import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RefreshTokenRepository;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.auth.service.AuditLogService;
import com.footwear.saas.modules.auth.service.TokenHashUtils;
import com.footwear.saas.modules.tenant.dto.AcceptInvitationRequest;
import com.footwear.saas.modules.tenant.dto.InviteStaffRequest;
import com.footwear.saas.modules.tenant.dto.StaffInvitationResponse;
import com.footwear.saas.modules.tenant.entity.StaffInvitation;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.StaffInvitationRepository;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.HashSet;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class StaffManagementService {

    private final StaffInvitationRepository staffInvitationRepository;
    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final AuditLogService auditLogService;
    private final long refreshExpirationMs;

    public StaffManagementService(
            StaffInvitationRepository staffInvitationRepository,
            TenantRepository tenantRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider,
            AuditLogService auditLogService,
            @Value("${app.jwt.refresh-expiration-ms:604800000}") long refreshExpirationMs
    ) {
        this.staffInvitationRepository = staffInvitationRepository;
        this.tenantRepository = tenantRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.auditLogService = auditLogService;
        this.refreshExpirationMs = refreshExpirationMs;
    }

    @Transactional
    public StaffInvitationResponse inviteStaff(
            String tenantId,
            Long currentUserId,
            InviteStaffRequest request,
            HttpServletRequest httpRequest
    ) {
        String email = request.getEmail().trim().toLowerCase();

        // 1. Role validation - cannot invite Super Admin
        String roleName = StringUtils.hasText(request.getRoleName())
                ? request.getRoleName().trim().toUpperCase()
                : "ROLE_STAFF";

        if (!roleName.startsWith("ROLE_")) {
            roleName = "ROLE_" + roleName;
        }

        if ("ROLE_SUPER_ADMIN".equalsIgnoreCase(roleName)) {
            throw new IllegalArgumentException("ROLE_SUPER_ADMIN cannot be invited via staff invitation");
        }

        // 2. Conflict Checks
        if (userRepository.existsByTenantIdAndEmail(tenantId, email)) {
            throw new ResourceConflictException("User with email '" + email + "' is already a member of this shop");
        }

        if (staffInvitationRepository.existsByTenantIdAndEmailAndStatus(tenantId, email, "PENDING")) {
            throw new ResourceConflictException("An active invitation is already pending for email: " + email);
        }

        // 3. Generate Secure Invitation Token
        String rawToken = TokenHashUtils.generateSecureToken();
        String tokenHash = TokenHashUtils.hashToken(rawToken);

        StaffInvitation invitation = StaffInvitation.builder()
                .tenantId(tenantId)
                .email(email)
                .roleName(roleName)
                .invitationTokenHash(tokenHash)
                .invitedByUserId(currentUserId)
                .status("PENDING")
                .expiresAt(Instant.now().plus(7, ChronoUnit.DAYS))
                .build();

        invitation = staffInvitationRepository.save(invitation);

        auditLogService.logEvent(
                tenantId,
                currentUserId,
                "OWNER",
                "STAFF_INVITED",
                "Staff invitation created for: " + email + " with role " + roleName,
                httpRequest
        );

        return StaffInvitationResponse.builder()
                .id(invitation.getId())
                .tenantId(invitation.getTenantId())
                .email(invitation.getEmail())
                .roleName(invitation.getRoleName())
                .invitationToken(rawToken) // Returned only on creation so inviter can share link
                .status(invitation.getStatus())
                .expiresAt(invitation.getExpiresAt())
                .createdAt(invitation.getCreatedAt())
                .build();
    }

    @Transactional
    public AuthResponse acceptInvitation(AcceptInvitationRequest request, HttpServletRequest httpRequest) {
        String rawToken = request.getToken().trim();
        String tokenHash = TokenHashUtils.hashToken(rawToken);

        StaffInvitation invitation = staffInvitationRepository.findByInvitationTokenHash(tokenHash)
                .orElseThrow(() -> new ResourceNotFoundException("Invalid or unknown invitation token"));

        if (!"PENDING".equalsIgnoreCase(invitation.getStatus())) {
            throw new IllegalArgumentException("Invitation is no longer pending (Status: " + invitation.getStatus() + ")");
        }

        if (invitation.getExpiresAt().isBefore(Instant.now())) {
            invitation.setStatus("EXPIRED");
            staffInvitationRepository.save(invitation);
            throw new IllegalArgumentException("Invitation has expired. Please request a new invitation.");
        }

        String tenantId = invitation.getTenantId();

        // Verify tenant is active
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant shop not found"));
        if (!"ACTIVE".equalsIgnoreCase(tenant.getStatus())) {
            throw new IllegalArgumentException("Tenant shop is suspended. Cannot onboard staff at this time.");
        }

        // Validate unique username and email in tenant
        String username = request.getUsername().trim();
        String email = invitation.getEmail().trim().toLowerCase();

        if (userRepository.existsByTenantIdAndUsername(tenantId, username)) {
            throw new ResourceConflictException("Username '" + username + "' is already taken in this shop");
        }
        if (userRepository.existsByTenantIdAndEmail(tenantId, email)) {
            throw new ResourceConflictException("Email '" + email + "' is already registered in this shop");
        }

        Role role = roleRepository.findByName(invitation.getRoleName())
                .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + invitation.getRoleName()));

        // Create user
        User user = User.builder()
                .tenantId(tenantId)
                .username(username)
                .email(email)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .isActive(true)
                .emailVerified(true)
                .roles(Set.of(role))
                .build();

        user = userRepository.save(user);

        // Mark invitation accepted
        invitation.setStatus("ACCEPTED");
        invitation.setAcceptedAt(Instant.now());
        staffInvitationRepository.save(invitation);

        // Issue tokens
        String accessToken = jwtTokenProvider.generateAccessToken(user);
        String rawRefreshToken = TokenHashUtils.generateSecureToken();
        String refreshTokenHash = TokenHashUtils.hashToken(rawRefreshToken);
        String familyId = UUID.randomUUID().toString();

        RefreshToken refreshToken = RefreshToken.builder()
                .user(user)
                .tokenHash(refreshTokenHash)
                .familyId(familyId)
                .isRevoked(false)
                .expiresAt(Instant.now().plusMillis(refreshExpirationMs))
                .build();

        refreshTokenRepository.save(refreshToken);

        auditLogService.logEvent(
                tenantId,
                user.getId(),
                user.getUsername(),
                "STAFF_ONBOARDED",
                "Staff member onboarded via invitation: " + user.getUsername(),
                httpRequest
        );

        UserSummaryDto userSummary = UserSummaryDto.builder()
                .id(user.getId())
                .tenantId(tenantId)
                .username(user.getUsername())
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .isActive(user.getIsActive())
                .emailVerified(user.getEmailVerified())
                .roles(Set.of(role.getName()))
                .build();

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(rawRefreshToken)
                .tokenType("Bearer")
                .expiresInMs(jwtTokenProvider.getExpirationMs())
                .user(userSummary)
                .build();
    }

    @Transactional(readOnly = true)
    public List<UserSummaryDto> listStaff(String tenantId) {
        return userRepository.findByTenantIdOrderByCreatedAtDesc(tenantId).stream()
                .map(u -> UserSummaryDto.builder()
                        .id(u.getId())
                        .tenantId(u.getTenantId())
                        .username(u.getUsername())
                        .email(u.getEmail())
                        .firstName(u.getFirstName())
                        .lastName(u.getLastName())
                        .isActive(u.getIsActive() != null ? u.getIsActive() : true)
                        .emailVerified(u.getEmailVerified() != null ? u.getEmailVerified() : false)
                        .roles(u.getRoles().stream().map(Role::getName).collect(Collectors.toSet()))
                        .build())
                .toList();
    }

    @Transactional(readOnly = true)
    public List<StaffInvitationResponse> listInvitations(String tenantId) {
        return staffInvitationRepository.findByTenantIdOrderByCreatedAtDesc(tenantId).stream()
                .map(inv -> StaffInvitationResponse.builder()
                        .id(inv.getId())
                        .tenantId(inv.getTenantId())
                        .email(inv.getEmail())
                        .roleName(inv.getRoleName())
                        .status(inv.getStatus())
                        .expiresAt(inv.getExpiresAt())
                        .createdAt(inv.getCreatedAt())
                        .acceptedAt(inv.getAcceptedAt())
                        .build())
                .toList();
    }

    @Transactional
    public void revokeInvitation(String tenantId, Long invitationId, HttpServletRequest httpRequest) {
        StaffInvitation invitation = staffInvitationRepository.findByIdAndTenantId(invitationId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found: " + invitationId));

        if (!"PENDING".equalsIgnoreCase(invitation.getStatus())) {
            throw new IllegalArgumentException("Cannot revoke invitation in status: " + invitation.getStatus());
        }

        invitation.setStatus("REVOKED");
        staffInvitationRepository.save(invitation);

        auditLogService.logEvent(
                tenantId,
                null,
                "OWNER",
                "STAFF_INVITATION_REVOKED",
                "Staff invitation revoked for email: " + invitation.getEmail(),
                httpRequest
        );
    }

    @Transactional
    public UserSummaryDto toggleStaffStatus(
            String tenantId,
            Long currentUserId,
            Long targetUserId,
            boolean active,
            HttpServletRequest httpRequest
    ) {
        User user = userRepository.findByIdAndTenantId(targetUserId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + targetUserId));

        if (currentUserId.equals(targetUserId)) {
            throw new IllegalArgumentException("You cannot deactivate your own account");
        }

        user.setIsActive(active);
        user = userRepository.save(user);

        if (!active) {
            // Terminate active sessions for deactivated staff
            refreshTokenRepository.revokeAllForUser(user.getId(), Instant.now());
        }

        auditLogService.logEvent(
                tenantId,
                currentUserId,
                user.getUsername(),
                "STAFF_STATUS_UPDATED",
                "Staff active status changed to: " + active + " for user: " + user.getUsername(),
                httpRequest
        );

        return UserSummaryDto.builder()
                .id(user.getId())
                .tenantId(user.getTenantId())
                .username(user.getUsername())
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .isActive(user.getIsActive() != null ? user.getIsActive() : true)
                .emailVerified(user.getEmailVerified() != null ? user.getEmailVerified() : false)
                .roles(user.getRoles().stream().map(Role::getName).collect(Collectors.toSet()))
                .build();
    }

    @Transactional(readOnly = true)
    public UserSummaryDto getStaffById(String tenantId, Long targetUserId) {
        User user = userRepository.findByIdAndTenantId(targetUserId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff member not found: " + targetUserId));

        return UserSummaryDto.builder()
                .id(user.getId())
                .tenantId(user.getTenantId())
                .username(user.getUsername())
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .isActive(user.getIsActive() != null ? user.getIsActive() : true)
                .emailVerified(user.getEmailVerified() != null ? user.getEmailVerified() : false)
                .roles(user.getRoles().stream().map(Role::getName).collect(Collectors.toSet()))
                .build();
    }

    @Transactional
    public UserSummaryDto assignStaffRole(
            String tenantId,
            Long currentUserId,
            Long targetUserId,
            String newRoleName,
            HttpServletRequest httpRequest
    ) {
        String rawRole = StringUtils.hasText(newRoleName) ? newRoleName.trim().toUpperCase() : "ROLE_STAFF";
        final String normalizedRole = rawRole.startsWith("ROLE_") ? rawRole : "ROLE_" + rawRole;

        if ("ROLE_SUPER_ADMIN".equalsIgnoreCase(normalizedRole)) {
            throw new IllegalArgumentException("ROLE_SUPER_ADMIN cannot be assigned at tenant level");
        }

        if (currentUserId.equals(targetUserId)) {
            throw new IllegalArgumentException("Users cannot modify their own role");
        }

        User user = userRepository.findByIdAndTenantId(targetUserId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff member not found: " + targetUserId));

        Role role = roleRepository.findByName(normalizedRole)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + normalizedRole));

        if (user.getRoles() == null) {
            user.setRoles(new HashSet<>());
        } else {
            try {
                user.getRoles().clear();
            } catch (UnsupportedOperationException e) {
                user.setRoles(new HashSet<>(user.getRoles()));
                user.getRoles().clear();
            }
        }
        user.getRoles().add(role);
        user = userRepository.save(user);

        auditLogService.logEvent(
                tenantId,
                currentUserId,
                user.getUsername(),
                "STAFF_ROLE_ASSIGNED",
                "Assigned role " + normalizedRole + " to user: " + user.getUsername(),
                httpRequest
        );

        return UserSummaryDto.builder()
                .id(user.getId())
                .tenantId(user.getTenantId())
                .username(user.getUsername())
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .isActive(user.getIsActive() != null ? user.getIsActive() : true)
                .emailVerified(user.getEmailVerified() != null ? user.getEmailVerified() : false)
                .roles(Set.of(role.getName()))
                .build();
    }
}

