package com.footwear.saas.modules.auth.service;

import com.footwear.saas.modules.auth.dto.ForgotPasswordRequest;
import com.footwear.saas.modules.auth.dto.ResetPasswordRequest;
import com.footwear.saas.modules.auth.entity.PasswordResetToken;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.PasswordResetTokenRepository;
import com.footwear.saas.modules.auth.repository.RefreshTokenRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.validation.PasswordPolicyValidator;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

@Service
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final AuditLogService auditLogService;
    private final String baseUrl;

    public PasswordResetService(
            UserRepository userRepository,
            PasswordResetTokenRepository passwordResetTokenRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            EmailService emailService,
            AuditLogService auditLogService,
            @Value("${app.frontend.base-url:${app.frontend.url:http://localhost:5173}}") String baseUrl
    ) {
        this.userRepository = userRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.auditLogService = auditLogService;
        this.baseUrl = baseUrl;
    }

    @Transactional
    public String requestPasswordReset(ForgotPasswordRequest request, HttpServletRequest httpRequest) {
        String email = request.getEmail().trim().toLowerCase();
        String tenantId = request.getTenantId();

        Optional<User> userOpt;
        if (StringUtils.hasText(tenantId)) {
            userOpt = userRepository.findByTenantIdAndEmail(tenantId.trim(), email);
        } else {
            var matches = userRepository.findAllByEmailIgnoreCase(email);
            userOpt = matches.size() == 1 ? Optional.of(matches.get(0)) : Optional.empty();
        }

        if (userOpt.isPresent()) {
            User user = userOpt.get();
            if (Boolean.TRUE.equals(user.getIsActive())) {
                // Invalidate existing reset tokens
                passwordResetTokenRepository.invalidateActiveTokensForUser(user.getId(), Instant.now());

                // Generate cryptographically secure token and store SHA-256 hash
                String rawToken = TokenHashUtils.generateSecureToken();
                String tokenHash = TokenHashUtils.hashToken(rawToken);

                PasswordResetToken resetToken = PasswordResetToken.builder()
                        .user(user)
                        .tokenHash(tokenHash)
                        .expiresAt(Instant.now().plus(15, ChronoUnit.MINUTES))
                        .isUsed(false)
                        .build();

                passwordResetTokenRepository.save(resetToken);

                String resetLink = baseUrl + "/reset-password?token=" + rawToken;
                emailService.sendPasswordResetEmail(user.getEmail(), resetLink);

                auditLogService.logEvent(
                        user.getTenantId(),
                        user.getId(),
                        user.getUsername(),
                        "PASSWORD_RESET_REQUESTED",
                        "Password reset requested for user",
                        httpRequest
                );
            }
        } else {
            log.info("Password reset requested for non-existent email: {}", email);
        }

        // Return non-revealing generic response
        return "If the email is registered, a password reset link has been sent.";
    }

    @Transactional
    public String resetPassword(ResetPasswordRequest request, HttpServletRequest httpRequest) {
        // Enforce password policy
        PasswordPolicyValidator.validate(request.getNewPassword());

        String rawToken = request.getToken().trim();
        String tokenHash = TokenHashUtils.hashToken(rawToken);

        PasswordResetToken resetToken = passwordResetTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired password reset token."));

        if (!resetToken.isValid()) {
            throw new IllegalArgumentException("Invalid or expired password reset token.");
        }

        // Atomically consume token (guarantees exactly-once execution under concurrent race conditions)
        int updated = passwordResetTokenRepository.consumeTokenAtomically(tokenHash, Instant.now());
        if (updated == 0) {
            throw new IllegalArgumentException("Invalid or expired password reset token.");
        }

        Long userId = resetToken.getUser().getId();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User associated with token not found."));

        // Update password and clear lockout
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
        userRepository.resetFailedLoginAttempts(user.getId());

        // Invalidate all active tokens for this user
        passwordResetTokenRepository.invalidateActiveTokensForUser(user.getId(), Instant.now());

        // Revoke all refresh tokens for this user
        refreshTokenRepository.revokeAllForUser(user.getId(), Instant.now());

        auditLogService.logEvent(
                user.getTenantId(),
                user.getId(),
                user.getUsername(),
                "PASSWORD_RESET_COMPLETED",
                "Password reset completed. Active refresh tokens revoked.",
                httpRequest
        );

        return "Password has been successfully reset. Please log in with your new password.";
    }
}

