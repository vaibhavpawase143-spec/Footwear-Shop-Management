package com.footwear.saas.modules.auth.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.common.response.ApiResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class AuthenticationRateLimitingFilter extends OncePerRequestFilter {

    private final AuthenticationRateLimiter rateLimiter;
    private final ClientIpResolver clientIpResolver;
    private final ObjectMapper objectMapper;

    public AuthenticationRateLimitingFilter(
            AuthenticationRateLimiter rateLimiter,
            ClientIpResolver clientIpResolver,
            ObjectMapper objectMapper
    ) {
        this.rateLimiter = rateLimiter;
        this.clientIpResolver = clientIpResolver;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        String uri = request.getRequestURI();
        String method = request.getMethod();

        if ("POST".equalsIgnoreCase(method)) {
            AuthenticationRateLimiter.ActionType actionType = resolveActionType(uri);

            if (actionType != null) {
                String clientIp = clientIpResolver.resolveClientIp(request);

                if (!rateLimiter.tryAcquire(clientIp, actionType)) {
                    long retryAfter = rateLimiter.getRetryAfterSeconds(clientIp, actionType);

                    response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.setHeader("Retry-After", String.valueOf(retryAfter));

                    String message;
                    if (actionType == AuthenticationRateLimiter.ActionType.ONBOARD_TENANT) {
                        message = "Too many onboarding attempts. Please try again later.";
                    } else if (actionType == AuthenticationRateLimiter.ActionType.LICENSE_ACTIVATE) {
                        message = "Too many failed activation attempts. Please try again later.";
                    } else if (actionType == AuthenticationRateLimiter.ActionType.LICENSE_PAYMENT_SUBMIT) {
                        message = "Too many payment submission attempts. Please try again later.";
                    } else if (actionType == AuthenticationRateLimiter.ActionType.ACCEPT_INVITATION) {
                        message = "Too many invitation acceptance attempts. Please try again later.";
                    } else {
                        message = "Too many authentication requests. Please try again later.";
                    }
                    ApiResponse<Void> errorResponse = ApiResponse.error(message);
                    response.getWriter().write(objectMapper.writeValueAsString(errorResponse));
                    return;
                }
            }
        }

        filterChain.doFilter(request, response);
    }

    private AuthenticationRateLimiter.ActionType resolveActionType(String uri) {
        if (uri.endsWith("/api/v1/auth/login")) {
            return AuthenticationRateLimiter.ActionType.LOGIN;
        } else if (uri.endsWith("/api/v1/auth/register")) {
            return AuthenticationRateLimiter.ActionType.REGISTER;
        } else if (uri.endsWith("/api/v1/auth/forgot-password")) {
            return AuthenticationRateLimiter.ActionType.FORGOT_PASSWORD;
        } else if (uri.endsWith("/api/v1/auth/reset-password")) {
            return AuthenticationRateLimiter.ActionType.RESET_PASSWORD;
        } else if (uri.endsWith("/api/v1/auth/verify-email")) {
            return AuthenticationRateLimiter.ActionType.VERIFY_EMAIL;
        } else if (uri.endsWith("/api/v1/auth/resend-verification")) {
            return AuthenticationRateLimiter.ActionType.RESEND_VERIFICATION;
        } else if (uri.endsWith("/api/v1/tenants/onboard")) {
            return AuthenticationRateLimiter.ActionType.ONBOARD_TENANT;
        } else if (uri.endsWith("/api/v1/license/activate")) {
            return AuthenticationRateLimiter.ActionType.LICENSE_ACTIVATE;
        } else if (uri.endsWith("/api/v1/license/payments/requests")) {
            return AuthenticationRateLimiter.ActionType.LICENSE_PAYMENT_SUBMIT;
        } else if (uri.endsWith("/api/v1/auth/invitation/accept")) {
            return AuthenticationRateLimiter.ActionType.ACCEPT_INVITATION;
        }
        return null;
    }
}

