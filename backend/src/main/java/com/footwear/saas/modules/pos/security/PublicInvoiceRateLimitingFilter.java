package com.footwear.saas.modules.pos.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.auth.security.ClientIpResolver;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * HTTP filter protecting public invoice endpoints:
 * <ul>
 *   <li>{@code GET /api/v1/public/invoices/{token}}</li>
 *   <li>{@code GET /api/v1/public/invoices/{token}/pdf}</li>
 *   <li>{@code GET /api/v1/public/invoices/{token}/qr}</li>
 * </ul>
 *
 * <p>Enforces application-level rate limiting on client IP before any database lookups
 * or CPU-intensive PDF/QR image generation occurs.
 */
@Component
public class PublicInvoiceRateLimitingFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(PublicInvoiceRateLimitingFilter.class);
    private static final String PUBLIC_INVOICE_BASE = "/api/v1/public/invoices";

    private final PublicInvoiceRateLimiter rateLimiter;
    private final ClientIpResolver clientIpResolver;
    private final ObjectMapper objectMapper;

    public PublicInvoiceRateLimitingFilter(
            PublicInvoiceRateLimiter rateLimiter,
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

        if (isPublicInvoicePath(uri)) {
            if (rateLimiter.isEnabled()) {
                String clientIp = clientIpResolver.resolveClientIp(request);

                if (!rateLimiter.tryAcquire(clientIp)) {
                    long retryAfter = rateLimiter.getRetryAfterSeconds(clientIp);

                    response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.setHeader("Retry-After", String.valueOf(Math.max(1, retryAfter)));

                    ApiResponse<Void> errorResponse = ApiResponse.error(
                            "Too many public invoice requests. Please try again later."
                    );
                    response.getWriter().write(objectMapper.writeValueAsString(errorResponse));
                    return;
                }
            }
        }

        filterChain.doFilter(request, response);
    }

    private boolean isPublicInvoicePath(String uri) {
        if (uri == null) {
            return false;
        }
        String normalized = uri.replaceAll("/+", "/");
        return normalized.equals(PUBLIC_INVOICE_BASE) || normalized.startsWith(PUBLIC_INVOICE_BASE + "/");
    }
}

