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
        // Email verification enforcement is disabled; onboarding/registration grants immediate workspace access.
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

