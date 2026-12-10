package com.footwear.saas.modules.auth.service;

import com.footwear.saas.common.exception.RateLimitExceededException;
import com.footwear.saas.common.exception.ResourceConflictException;
import com.footwear.saas.common.exception.ResourceNotFoundException;
import com.footwear.saas.common.exception.TokenReuseException;
import com.footwear.saas.modules.auth.dto.*;
import com.footwear.saas.modules.auth.entity.RefreshToken;
import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RefreshTokenRepository;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.AuthenticationRateLimiter;
import com.footwear.saas.modules.auth.security.ClientIpResolver;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.multitenancy.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final TenantRepository tenantRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final AuditLogService auditLogService;
    private final ClientIpResolver clientIpResolver;
    private final AuthenticationRateLimiter rateLimiter;
    private final EmailVerificationService emailVerificationService;
    private final long refreshExpirationMs;

    public AuthService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            RefreshTokenRepository refreshTokenRepository,
            TenantRepository tenantRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider,
            AuditLogService auditLogService,
            ClientIpResolver clientIpResolver,
            AuthenticationRateLimiter rateLimiter,
            EmailVerificationService emailVerificationService,
            @Value("${app.jwt.refresh-expiration-ms:604800000}") long refreshExpirationMs
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.tenantRepository = tenantRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.auditLogService = auditLogService;
        this.clientIpResolver = clientIpResolver;
        this.rateLimiter = rateLimiter;
        this.emailVerificationService = emailVerificationService;
        this.refreshExpirationMs = refreshExpirationMs;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request, HttpServletRequest httpRequest) {
        String tenantId = request.getTenantId().trim();

        // 1. Verify tenant exists and is active
        var tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + tenantId));

        if (!"ACTIVE".equalsIgnoreCase(tenant.getStatus())) {
            throw new IllegalArgumentException("Tenant is not active. Onboarding disabled for: " + tenantId);
        }

        // 2. Validate role requested - Super Admin cannot be self-registered
        String normalizedRole = StringUtils.hasText(request.getRole())
                ? request.getRole().trim().toUpperCase()
                : "ROLE_SHOP_OWNER";

        if (!normalizedRole.startsWith("ROLE_")) {
            normalizedRole = "ROLE_" + normalizedRole;
        }

        if ("ROLE_SUPER_ADMIN".equalsIgnoreCase(normalizedRole)) {
            throw new IllegalArgumentException("ROLE_SUPER_ADMIN cannot be registered via public registration");
        }

        final String roleName = normalizedRole;
        Role role = roleRepository.findByName(roleName)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + roleName));

        // 3. Check for unique username and email within tenant
        if (userRepository.existsByTenantIdAndUsername(tenantId, request.getUsername().trim())) {
            throw new ResourceConflictException("Username '" + request.getUsername() + "' is already taken in this shop");
        }
        if (userRepository.existsByTenantIdAndEmail(tenantId, request.getEmail().trim().toLowerCase())) {
            throw new ResourceConflictException("Email '" + request.getEmail() + "' is already registered in this shop");
        }

        // 4. Create and persist user
        User user = User.builder()
                .tenantId(tenantId)
                .username(request.getUsername().trim())
                .email(request.getEmail().trim().toLowerCase())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .isActive(true)
                .roles(Set.of(role))
                .build();

        user = userRepository.save(user);

        // 5. Issue Tokens
        String accessToken = jwtTokenProvider.generateAccessToken(user);
        String rawRefreshToken = TokenHashUtils.generateSecureToken();
        String tokenHash = TokenHashUtils.hashToken(rawRefreshToken);
        String familyId = UUID.randomUUID().toString();

        RefreshToken refreshToken = RefreshToken.builder()
                .user(user)
                .tokenHash(tokenHash)
                .familyId(familyId)
                .isRevoked(false)
                .expiresAt(Instant.now().plusMillis(refreshExpirationMs))
                .build();

        refreshTokenRepository.save(refreshToken);

        // 6. Generate and dispatch email verification token (P2 Email Verification)
        emailVerificationService.createAndSendVerificationToken(user, httpRequest);

        // 7. Audit Event
        auditLogService.logEvent(
                tenantId,
                user.getId(),
                user.getUsername(),
                "USER_REGISTERED",
                "New user registered with role " + role.getName(),
                httpRequest
        );

        return buildAuthResponse(user, accessToken, rawRefreshToken);
    }

    @Transactional(noRollbackFor = {BadCredentialsException.class, RateLimitExceededException.class})
    public AuthResponse login(LoginRequest request, HttpServletRequest httpRequest) {
        String identifier = request.getUsernameOrEmail().trim();
        String requestedTenant = StringUtils.hasText(request.getTenantId())
                ? request.getTenantId().trim()
                : TenantContext.getTenantId();

        User user = null;

        // Tenant-scoped user lookup
        if (StringUtils.hasText(requestedTenant)) {
            user = userRepository.findByTenantIdAndUsername(requestedTenant, identifier)
                    .or(() -> userRepository.findByTenantIdAndEmail(requestedTenant, identifier.toLowerCase()))
                    .orElse(null);
        }

        // Fallback for email-only login when no explicit tenant was requested, or global Super Admin login
        if (user == null) {
            if (!StringUtils.hasText(requestedTenant) && identifier.contains("@")) {
                List<User> emailMatches = userRepository.findAllByEmailIgnoreCase(identifier);
                if (emailMatches.size() == 1) {
                    user = emailMatches.get(0);
                } else if (emailMatches.size() > 1) {
                    throw new IllegalArgumentException(
                            "Multiple shops are linked to this email. Please enter your Shop / Workspace ID to sign in."
                    );
                }
            }
            if (user == null) {
                var globalUser = userRepository.findByUsername(identifier)
                        .or(() -> userRepository.findByEmail(identifier.toLowerCase()));
                if (globalUser.isPresent() && isSuperAdmin(globalUser.get())) {
                    user = globalUser.get();
                }
            }
        }

        // Failed login check
        if (user == null || Boolean.FALSE.equals(user.getIsActive())) {
            auditLogService.logEvent(
                    requestedTenant,
                    null,
                    identifier,
                    "LOGIN_FAILED",
                    "Invalid username/email or inactive user account",
                    httpRequest
            );
            throw new BadCredentialsException("Invalid username or password");
        }

        // ISS-AUTH-06: Privileged protection for Super Admin via strict IP rate limiting (3 attempts / 5 mins)
        // This prevents Lockout DoS attacks while strictly preventing brute force guessing.
        if (isSuperAdmin(user)) {
            String clientIp = clientIpResolver.resolveClientIp(httpRequest);
            if (!rateLimiter.tryAcquire(clientIp, AuthenticationRateLimiter.ActionType.SUPER_ADMIN_LOGIN)) {
                long retryAfter = rateLimiter.getRetryAfterSeconds(clientIp, AuthenticationRateLimiter.ActionType.SUPER_ADMIN_LOGIN);
                auditLogService.logEvent(
                        null,
                        user.getId(),
                        user.getUsername(),
                        "SUPER_ADMIN_RATE_LIMITED",
                        "Super admin login rate limit exceeded for IP: " + clientIp,
                        httpRequest
                );
                throw new RateLimitExceededException("Too many login attempts for super admin. Please try again later.", retryAfter);
            }
        } else {
            // Check if tenant user account is temporarily locked (using DB value)
            Instant lockedUntil = userRepository.getAccountLockedUntil(user.getId());
            if (lockedUntil != null && lockedUntil.isAfter(Instant.now())) {
                auditLogService.logEvent(
                        user.getTenantId(),
                        user.getId(),
                        user.getUsername(),
                        "ACCOUNT_LOCKED",
                        "Login attempt blocked: Account is temporarily locked due to excessive failed attempts",
                        httpRequest
                );
                throw new BadCredentialsException("Account is temporarily locked due to multiple failed login attempts. Please try again after 15 minutes or reset your password.");
            }
        }

        // Validate tenant status (prevent suspended shop users from logging in)
        if (!isSuperAdmin(user)) {
            var tenantOpt = tenantRepository.findById(user.getTenantId());
            if (tenantOpt.isPresent() && "SUSPENDED".equalsIgnoreCase(tenantOpt.get().getStatus())) {
                auditLogService.logEvent(
                        user.getTenantId(),
                        user.getId(),
                        user.getUsername(),
                        "SUSPENDED_TENANT_ACCESS_BLOCKED",
                        "Login attempt blocked: Tenant shop is suspended",
                        httpRequest
                );
                throw new BadCredentialsException("Shop account is suspended. Please contact the platform administrator.");
            }
        }

        // Verify password
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            if (isSuperAdmin(user)) {
                userRepository.incrementFailedAttemptsOnly(user.getId());
                auditLogService.logEvent(
                        null,
                        user.getId(),
                        user.getUsername(),
                        "SUPER_ADMIN_FAILED_LOGIN",
                        "Failed login attempt for Super Admin from IP: " + clientIpResolver.resolveClientIp(httpRequest),
                        httpRequest
                );
            } else {
                Instant lockUntil = Instant.now().plus(15, ChronoUnit.MINUTES);
                userRepository.recordFailedLoginAttempt(user.getId(), 5, lockUntil);
                Integer currentAttempts = userRepository.getFailedLoginAttempts(user.getId());
                int attemptsCount = currentAttempts != null ? currentAttempts : 1;

                if (attemptsCount >= 5) {
                    auditLogService.logEvent(
                            user.getTenantId(),
                            user.getId(),
                            user.getUsername(),
                            "ACCOUNT_LOCKED",
                            "Account locked for 15 minutes after " + attemptsCount + " consecutive failed login attempts",
                            httpRequest
                    );
                }

                auditLogService.logEvent(
                        user.getTenantId(),
                        user.getId(),
                        user.getUsername(),
                        "LOGIN_FAILED",
                        "Bad credentials provided. Failed attempts: " + attemptsCount,
                        httpRequest
                );
            }
            throw new BadCredentialsException("Invalid username or password");
        }

        // Password verification succeeded: reset any failed attempts and lockout atomically in DB
        userRepository.resetFailedLoginAttempts(user.getId());

        // Successful authentication: issue tokens
        String accessToken = jwtTokenProvider.generateAccessToken(user);
        String rawRefreshToken = TokenHashUtils.generateSecureToken();
        String tokenHash = TokenHashUtils.hashToken(rawRefreshToken);
        String familyId = UUID.randomUUID().toString();

        RefreshToken refreshToken = RefreshToken.builder()
                .user(user)
                .tokenHash(tokenHash)
                .familyId(familyId)
                .isRevoked(false)
                .expiresAt(Instant.now().plusMillis(refreshExpirationMs))
                .build();

        refreshTokenRepository.save(refreshToken);

        auditLogService.logEvent(
                user.getTenantId(),
                user.getId(),
                user.getUsername(),
                "LOGIN_SUCCESS",
                "User successfully logged in",
                httpRequest
        );

        return buildAuthResponse(user, accessToken, rawRefreshToken);
    }

    @Transactional(noRollbackFor = TokenReuseException.class)
    public AuthResponse refreshToken(RefreshTokenRequest request, HttpServletRequest httpRequest) {
        String rawToken = request.getRefreshToken().trim();
        String incomingHash = TokenHashUtils.hashToken(rawToken);

        RefreshToken storedToken = refreshTokenRepository.findByTokenHash(incomingHash)
                .orElseThrow(() -> {
                    auditLogService.logEvent(null, null, "UNKNOWN", "REFRESH_FAILED", "Unknown refresh token presented", httpRequest);
                    return new BadCredentialsException("Invalid refresh token");
                });

        User user = storedToken.getUser();

        // 0. Active status & tenant suspension validation
        if (user == null || Boolean.FALSE.equals(user.getIsActive())) {
            storedToken.setIsRevoked(true);
            storedToken.setRevokedAt(Instant.now());
            refreshTokenRepository.save(storedToken);
            throw new BadCredentialsException("Invalid refresh token");
        }

        if (user.getTenantId() != null) {
            var tenantOpt = tenantRepository.findById(user.getTenantId());
            if (tenantOpt.isPresent() && "SUSPENDED".equalsIgnoreCase(tenantOpt.get().getStatus())) {
                throw new BadCredentialsException("Shop account is suspended. Please contact the platform administrator.");
            }
        }

        // 1. REUSE DETECTION: If token was already revoked, whole family is compromised!
        if (Boolean.TRUE.equals(storedToken.getIsRevoked())) {
            log.warn("SECURITY ALERT: Refresh token reuse detected for user {} in family {}",
                    user.getUsername(), storedToken.getFamilyId());
            // Immediately revoke all tokens in this family
            refreshTokenRepository.revokeFamily(storedToken.getFamilyId(), Instant.now());
            auditLogService.logEvent(
                    user.getTenantId(),
                    user.getId(),
                    user.getUsername(),
                    "TOKEN_REUSE_DETECTED",
                    "Compromised refresh token reused. All active family tokens revoked.",
                    httpRequest
            );
            throw new TokenReuseException("Refresh token was previously revoked or reused. All associated sessions have been revoked for security.");
        }

        // 2. EXPIRATION CHECK
        if (storedToken.getExpiresAt().isBefore(Instant.now())) {
            storedToken.setIsRevoked(true);
            storedToken.setRevokedAt(Instant.now());
            refreshTokenRepository.save(storedToken);

            auditLogService.logEvent(
                    user.getTenantId(),
                    user.getId(),
                    user.getUsername(),
                    "REFRESH_FAILED",
                    "Refresh token expired",
                    httpRequest
            );
            throw new BadCredentialsException("Refresh token has expired. Please sign in again.");
        }

        // 3. REFRESH TOKEN ROTATION
        // Generate new token pair
        String newRawRefreshToken = TokenHashUtils.generateSecureToken();
        String newHash = TokenHashUtils.hashToken(newRawRefreshToken);

        // Mark current token as revoked and replaced
        storedToken.setIsRevoked(true);
        storedToken.setRevokedAt(Instant.now());
        storedToken.setReplacedByHash(newHash);
        refreshTokenRepository.save(storedToken);

        // Persist new token in the same token family
        RefreshToken nextToken = RefreshToken.builder()
                .user(user)
                .tokenHash(newHash)
                .familyId(storedToken.getFamilyId())
                .isRevoked(false)
                .expiresAt(Instant.now().plusMillis(refreshExpirationMs))
                .build();
        refreshTokenRepository.save(nextToken);

        // Generate new access token
        String newAccessToken = jwtTokenProvider.generateAccessToken(user);

        auditLogService.logEvent(
                user.getTenantId(),
                user.getId(),
                user.getUsername(),
                "TOKEN_REFRESH",
                "Refresh token rotated successfully",
                httpRequest
        );

        return buildAuthResponse(user, newAccessToken, newRawRefreshToken);
    }

    @Transactional
    public void logout(LogoutRequest request, HttpServletRequest httpRequest) {
        String rawToken = request.getRefreshToken().trim();
        String incomingHash = TokenHashUtils.hashToken(rawToken);

        var tokenOpt = refreshTokenRepository.findByTokenHash(incomingHash);
        if (tokenOpt.isPresent()) {
            RefreshToken token = tokenOpt.get();
            if (!Boolean.TRUE.equals(token.getIsRevoked())) {
                token.setIsRevoked(true);
                token.setRevokedAt(Instant.now());
                refreshTokenRepository.save(token);

                auditLogService.logEvent(
                        token.getUser().getTenantId(),
                        token.getUser().getId(),
                        token.getUser().getUsername(),
                        "LOGOUT",
                        "User logged out and refresh token was revoked",
                        httpRequest
                );
            }
        }
    }

    private boolean isSuperAdmin(User user) {
        return user.getRoles().stream()
                .anyMatch(r -> "ROLE_SUPER_ADMIN".equalsIgnoreCase(r.getName()));
    }

    private AuthResponse buildAuthResponse(User user, String accessToken, String rawRefreshToken) {
        Set<String> roleNames = user.getRoles().stream()
                .map(Role::getName)
                .collect(Collectors.toSet());

        UserSummaryDto userSummary = UserSummaryDto.builder()
                .id(user.getId())
                .tenantId(user.getTenantId())
                .username(user.getUsername())
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .isActive(user.getIsActive() != null ? user.getIsActive() : true)
                .emailVerified(user.getEmailVerified())
                .roles(roleNames)
                .build();

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(rawRefreshToken)
                .tokenType("Bearer")
                .expiresInMs(jwtTokenProvider.getExpirationMs())
                .user(userSummary)
                .build();
    }
}
