package com.footwear.saas.modules.auth.service;

import com.footwear.saas.common.exception.RateLimitExceededException;
import com.footwear.saas.modules.auth.dto.ResendVerificationRequest;
import com.footwear.saas.modules.auth.dto.UserSummaryDto;
import com.footwear.saas.modules.auth.dto.VerifyEmailRequest;
import com.footwear.saas.modules.auth.entity.EmailVerificationToken;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.EmailVerificationTokenRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.AuthenticationRateLimiter;
import com.footwear.saas.modules.auth.security.ClientIpResolver;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

@Service
public class EmailVerificationService {

    private static final Logger log = LoggerFactory.getLogger(EmailVerificationService.class);
    private static final String GENERIC_RESEND_RESPONSE = "If the email is registered and unverified, a verification email has been sent.";

    private final EmailVerificationTokenRepository emailVerificationTokenRepository;
    private final UserRepository userRepository;
    private final EmailService emailService;
    private final AuditLogService auditLogService;
    private final AuthenticationRateLimiter rateLimiter;
    private final ClientIpResolver clientIpResolver;
    private final long tokenExpirationHours;

    public EmailVerificationService(
            EmailVerificationTokenRepository emailVerificationTokenRepository,
            UserRepository userRepository,
            EmailService emailService,
            AuditLogService auditLogService,
            AuthenticationRateLimiter rateLimiter,
            ClientIpResolver clientIpResolver,
            @Value("${app.auth.verification-token-expiration-hours:24}") long tokenExpirationHours
    ) {
        this.emailVerificationTokenRepository = emailVerificationTokenRepository;
        this.userRepository = userRepository;
        this.emailService = emailService;
        this.auditLogService = auditLogService;
        this.rateLimiter = rateLimiter;
        this.clientIpResolver = clientIpResolver;
        this.tokenExpirationHours = tokenExpirationHours;
    }

    @Transactional
    public String createAndSendVerificationToken(User user, HttpServletRequest httpRequest) {
        if (user == null) {
            return null;
        }

        // Invalidate active tokens for this user
        emailVerificationTokenRepository.invalidateActiveTokensForUser(user.getId(), Instant.now());

        // Generate cryptographically secure token
        String rawToken = TokenHashUtils.generateSecureToken();
        String tokenHash = TokenHashUtils.hashToken(rawToken);

        EmailVerificationToken token = EmailVerificationToken.builder()
                .user(user)
                .tenantId(user.getTenantId())
                .tokenHash(tokenHash)
                .expiresAt(Instant.now().plus(tokenExpirationHours, ChronoUnit.HOURS))
                .isUsed(false)
                .build();

        emailVerificationTokenRepository.save(token);

        // Dispatch via email service after transaction commit to ensure database consistency
        // and prevent uncommitted token delivery or rollback on mail server failure
        final String recipientEmail = user.getEmail();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    CompletableFuture.runAsync(() -> dispatchVerificationEmailSafe(recipientEmail, rawToken));
                }
            });
        } else {
            CompletableFuture.runAsync(() -> dispatchVerificationEmailSafe(recipientEmail, rawToken));
        }

        auditLogService.logEvent(
                user.getTenantId(),
                user.getId(),
                user.getUsername(),
                "EMAIL_VERIFICATION_SENT",
                "Verification token generated and dispatched to recipient",
                httpRequest
        );

        return rawToken;
    }

    private void dispatchVerificationEmailSafe(String recipientEmail, String rawToken) {
        try {
            emailService.sendVerificationEmail(recipientEmail, rawToken);
        } catch (Exception ex) {
            log.error("Failed to deliver verification email to recipient [{}]: {}",
                    maskEmail(recipientEmail), ex.getMessage());
        }
    }

    @Transactional
    public UserSummaryDto completeVerificationWhenMailUnconfigured(UserPrincipal principal, HttpServletRequest httpRequest) {
        if (principal == null || principal.getId() == null) {
            throw new IllegalArgumentException("Authentication is required.");
        }
        if (emailService.isConfigured()) {
            throw new IllegalStateException("Email verification cannot be skipped while SMTP mail delivery is active.");
        }

        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new IllegalArgumentException("User account not found."));

        if (!Boolean.TRUE.equals(user.getEmailVerified())) {
            user.setEmailVerified(true);
            userRepository.save(user);
            emailVerificationTokenRepository.invalidateActiveTokensForUser(user.getId(), Instant.now());

            auditLogService.logEvent(
                    user.getTenantId(),
                    user.getId(),
                    user.getUsername(),
                    "EMAIL_VERIFIED_DEV_FALLBACK",
                    "Email verified via unconfigured-mail fallback",
                    httpRequest
            );
        }

        return UserSummaryDto.builder()
                .id(user.getId())
                .tenantId(user.getTenantId())
                .username(user.getUsername())
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .isActive(user.getIsActive())
                .emailVerified(true)
                .roles(user.getRoles().stream().map(r -> r.getName()).collect(Collectors.toSet()))
                .build();
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "***";
        }
        String[] parts = email.split("@");
        String name = parts[0];
        String domain = parts[1];
        String maskedName = name.length() > 2
                ? name.charAt(0) + "***" + name.charAt(name.length() - 1)
                : "***";
        return maskedName + "@" + domain;
    }

    @Transactional
    public String verifyEmail(VerifyEmailRequest request, HttpServletRequest httpRequest) {
        String clientIp = clientIpResolver.resolveClientIp(httpRequest);
        if (!rateLimiter.tryAcquire(clientIp, AuthenticationRateLimiter.ActionType.VERIFY_EMAIL)) {
            long retryAfter = rateLimiter.getRetryAfterSeconds(clientIp, AuthenticationRateLimiter.ActionType.VERIFY_EMAIL);
            throw new RateLimitExceededException("Too many verification attempts. Please try again later.", retryAfter);
        }

        String rawToken = request.getToken().trim();
        String tokenHash = TokenHashUtils.hashToken(rawToken);

        Optional<EmailVerificationToken> tokenOpt = emailVerificationTokenRepository.findByTokenHash(tokenHash);
        if (tokenOpt.isEmpty()) {
            throw new IllegalArgumentException("Invalid or expired verification token.");
        }

        EmailVerificationToken token = tokenOpt.get();

        if (token.isExpired()) {
            throw new IllegalArgumentException("Verification token has expired. Please request a new verification email.");
        }

        if (Boolean.TRUE.equals(token.getIsUsed())) {
            throw new IllegalArgumentException("Verification token has already been used.");
        }

        // Atomically consume token to prevent concurrent race condition reuse
        int updated = emailVerificationTokenRepository.consumeTokenAtomically(tokenHash, Instant.now());
        if (updated == 0) {
            throw new IllegalArgumentException("Invalid or expired verification token.");
        }

        // Update user state
        Long userId = token.getUser().getId();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User associated with verification token not found."));

        user.setEmailVerified(true);
        userRepository.save(user);

        // Invalidate any other active verification tokens for this user
        emailVerificationTokenRepository.invalidateActiveTokensForUser(user.getId(), Instant.now());

        auditLogService.logEvent(
                user.getTenantId(),
                user.getId(),
                user.getUsername(),
                "EMAIL_VERIFIED",
                "Email address successfully verified",
                httpRequest
        );

        return "Email has been successfully verified.";
    }

    @Transactional
    public String resendVerification(ResendVerificationRequest request, HttpServletRequest httpRequest) {
        String clientIp = clientIpResolver.resolveClientIp(httpRequest);
        if (!rateLimiter.tryAcquire(clientIp, AuthenticationRateLimiter.ActionType.RESEND_VERIFICATION)) {
            long retryAfter = rateLimiter.getRetryAfterSeconds(clientIp, AuthenticationRateLimiter.ActionType.RESEND_VERIFICATION);
            throw new RateLimitExceededException("Too many resend verification attempts. Please try again later.", retryAfter);
        }

        String email = request.getEmail().trim().toLowerCase();
        String requestedTenant = StringUtils.hasText(request.getTenantId()) ? request.getTenantId().trim() : null;

        User user = null;
        if (StringUtils.hasText(requestedTenant)) {
            user = userRepository.findByTenantIdAndEmail(requestedTenant, email).orElse(null);
        } else {
            user = userRepository.findByEmail(email).orElse(null);
        }

        // Anti-enumeration: Return generic message if user is missing, inactive, or already verified
        if (user == null || Boolean.FALSE.equals(user.getIsActive())) {
            return GENERIC_RESEND_RESPONSE;
        }

        if (Boolean.TRUE.equals(user.getEmailVerified())) {
            return GENERIC_RESEND_RESPONSE;
        }

        // User exists and is unverified: dispatch token
        createAndSendVerificationToken(user, httpRequest);

        return GENERIC_RESEND_RESPONSE;
    }
}

