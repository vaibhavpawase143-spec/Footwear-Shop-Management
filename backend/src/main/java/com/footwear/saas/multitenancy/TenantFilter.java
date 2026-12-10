package com.footwear.saas.multitenancy;

import com.footwear.saas.config.SecurityResponseUtils;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * Filter that intercepts incoming HTTP requests and securely manages the active tenant context.
 * 
 * Security Guarantees:
 * 1. Never trusts X-Tenant-ID header alone for authorization.
 * 2. If authenticated, validates that regular tenant users (ROLE_SHOP_OWNER, ROLE_STAFF)
 *    only access their bound tenant. Reject cross-tenant attempts with 403 Forbidden.
 * 3. Enforces real-time Tenant Status: Suspended tenants receive 403 Forbidden on protected operations.
 * 4. Super Admins (ROLE_SUPER_ADMIN) may operate cross-tenant by passing X-Tenant-ID.
 * 5. Always cleans up TenantContext in finally block to prevent thread pool leaks.
 */
@Component
public class TenantFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(TenantFilter.class);
    public static final String TENANT_HEADER = "X-Tenant-ID";

    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;

    public TenantFilter(TenantRepository tenantRepository, UserRepository userRepository) {
        this.tenantRepository = tenantRepository;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        String headerTenantId = request.getHeader(TENANT_HEADER);

        try {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

            if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
                // Authenticated Request
                if (principal.isSuperAdmin()) {
                    // Super Admin policy: Can operate across any tenant or platform-wide
                    if (StringUtils.hasText(headerTenantId)) {
                        TenantContext.setTenantId(headerTenantId.trim());
                        log.trace("Super Admin context switched to tenant: {}", headerTenantId.trim());
                    } else {
                        TenantContext.clear();
                    }
                } else {
                    // Tenant User policy: Must strictly match user's bound tenant
                    String authenticatedTenantId = principal.getTenantId();

                    if (StringUtils.hasText(headerTenantId) && !headerTenantId.trim().equalsIgnoreCase(authenticatedTenantId)) {
                        log.warn("Cross-tenant access attempt rejected! Authenticated tenant: {}, Requested header tenant: {}",
                                authenticatedTenantId, headerTenantId);
                        SecurityResponseUtils.writeErrorResponse(
                                response,
                                HttpStatus.FORBIDDEN,
                                "Cross-tenant access forbidden: User does not belong to the requested tenant"
                        );
                        return;
                    }

                    // Validate real-time tenant status (prevent suspended tenants from operating)
                    Optional<Tenant> tenantOpt = tenantRepository.findById(authenticatedTenantId);
                    if (tenantOpt.isPresent() && "SUSPENDED".equalsIgnoreCase(tenantOpt.get().getStatus())) {
                        log.warn("Suspended tenant access blocked! Tenant: {}", authenticatedTenantId);
                        SecurityResponseUtils.writeErrorResponse(
                                response,
                                HttpStatus.FORBIDDEN,
                                "Shop account is suspended. Protected operations are disabled."
                        );
                        return;
                    }

                    // Validate real-time user active status (prevent deactivated staff from operating)
                    if (principal.getId() != null) {
                        boolean active = userRepository.findIsActiveById(principal.getId()).orElse(false);
                        if (!active) {
                            log.warn("Deactivated user access blocked! User ID: {}, Username: {}", principal.getId(), principal.getUsername());
                            SecurityResponseUtils.writeErrorResponse(
                                    response,
                                    HttpStatus.FORBIDDEN,
                                    "User account is deactivated. Access denied."
                            );
                            return;
                        }
                    }

                    // Enforce authenticated tenant identity, ignoring any header manipulation
                    TenantContext.setTenantId(authenticatedTenantId);
                }
            } else {
                // Unauthenticated Request (e.g. login, health check, public onboarding)
                if (StringUtils.hasText(headerTenantId)) {
                    TenantContext.setTenantId(headerTenantId.trim());
                }
            }

            filterChain.doFilter(request, response);
        } finally {
            // Critical: Always clear tenant context to avoid leaking into pooled server threads
            TenantContext.clear();
        }
    }
}
