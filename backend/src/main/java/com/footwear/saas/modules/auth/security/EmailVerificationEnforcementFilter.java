package com.footwear.saas.modules.auth.security;

import com.footwear.saas.config.SecurityResponseUtils;
import com.footwear.saas.modules.auth.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class EmailVerificationEnforcementFilter extends OncePerRequestFilter {

    private final UserRepository userRepository;
    private final boolean requireEmailVerification;

    public EmailVerificationEnforcementFilter(
            UserRepository userRepository,
            @Value("${app.security.require-email-verification:false}") boolean requireEmailVerification
    ) {
        this.userRepository = userRepository;
        this.requireEmailVerification = requireEmailVerification;
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        if (!requireEmailVerification) {
            filterChain.doFilter(request, response);
            return;
        }

        String uri = request.getRequestURI();

        // 1. Allow public and authentication-management endpoints
        if (isExemptUri(uri)) {
            filterChain.doFilter(request, response);
            return;
        }

        // 2. Check authenticated principal
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated() && authentication.getPrincipal() instanceof UserPrincipal principal) {
            // Super Admin retains platform-level administrative access
            if (!principal.isSuperAdmin()) {
                boolean verified = principal.isEmailVerified();
                if (!verified) {
                    // Check database directly in case email was recently verified without token reissue
                    verified = userRepository.findById(principal.getId())
                            .map(u -> Boolean.TRUE.equals(u.getEmailVerified()))
                            .orElse(false);
                }

                if (!verified) {
                    SecurityResponseUtils.writeErrorResponse(
                            response,
                            HttpStatus.FORBIDDEN,
                            "Email verification required. Please verify your email address to access application features."
                    );
                    return;
                }
            }
        }

        filterChain.doFilter(request, response);
    }

    private boolean isExemptUri(String uri) {
        if (uri == null) {
            return false;
        }
        return uri.startsWith("/api/v1/auth/")
                || uri.startsWith("/api/v1/health")
                || uri.startsWith("/api/v1/public/")
                || uri.startsWith("/v3/api-docs")
                || uri.startsWith("/swagger-ui")
                || uri.equals("/swagger-ui.html")
                || uri.equals("/error");
    }
}

