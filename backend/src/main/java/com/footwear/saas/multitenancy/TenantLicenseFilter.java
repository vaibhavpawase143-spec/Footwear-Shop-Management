package com.footwear.saas.multitenancy;

import com.footwear.saas.config.SecurityResponseUtils;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.license.entity.LicenseStatus;
import com.footwear.saas.modules.license.entity.TenantLicense;
import com.footwear.saas.modules.license.service.LicenseService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Filter enforcing license lifecycle restrictions across the multi-tenant SaaS application.
 * 
 * Rules:
 * 1. Read operations (GET, HEAD, OPTIONS) are ALWAYS permitted so expired tenants can view historical data, sales and reports.
 * 2. Unauthenticated and public endpoints (auth, public invoices, onboarding, health) are exempt.
 * 3. Super Admins are exempt.
 * 4. License endpoints (/api/v1/license/**) are exempt for self-service renewal/status inspection.
 * 5. Protected write operations (POST, PUT, DELETE, PATCH) on expired/suspended/revoked licenses are BLOCKED with 403 Forbidden.
 * 6. Grandfathered/legacy tenants with no license record are permitted with warning.
 */
@Component
public class TenantLicenseFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(TenantLicenseFilter.class);
    private final LicenseService licenseService;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    private static final List<String> EXEMPT_PATHS = List.of(
            "/api/v1/health/**",
            "/api/v1/public/**",
            "/api/v1/auth/**",
            "/api/v1/tenants/onboard",
            "/api/v1/license/**",
            "/api/v1/backup/download",
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "/swagger-ui.html"
    );

    public TenantLicenseFilter(LicenseService licenseService) {
        this.licenseService = licenseService;
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {

        // 1. Read-only HTTP methods are always permitted
        String method = request.getMethod();
        if (HttpMethod.GET.matches(method) || HttpMethod.HEAD.matches(method) || HttpMethod.OPTIONS.matches(method)) {
            filterChain.doFilter(request, response);
            return;
        }

        // 2. Exempt URI patterns
        String requestPath = request.getRequestURI();
        for (String pattern : EXEMPT_PATHS) {
            if (pathMatcher.match(pattern, requestPath)) {
                filterChain.doFilter(request, response);
                return;
            }
        }

        // 3. Resolve Authentication
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            // Not authenticated yet, pass through to Spring Security
            filterChain.doFilter(request, response);
            return;
        }

        // 4. Super Admin is exempt
        if (principal.isSuperAdmin()) {
            filterChain.doFilter(request, response);
            return;
        }

        // 5. Enforce License Restrictions on Write Requests (POST, PUT, DELETE, PATCH)
        String tenantId = principal.getTenantId();
        if (tenantId != null) {
            TenantLicense license = licenseService.evaluateAndSyncLicenseStatus(tenantId);
            if (license != null) {
                LicenseStatus status = license.getLicenseStatus();
                if (status == LicenseStatus.EXPIRED) {
                    log.warn("Blocked write operation [{}] {} for tenant '{}' with EXPIRED license", method, requestPath, tenantId);
                    SecurityResponseUtils.writeErrorResponse(
                            response,
                            HttpStatus.FORBIDDEN,
                            "Shop license has expired. Protected write operations are disabled. Please renew your subscription."
                    );
                    return;
                } else if (status == LicenseStatus.SUSPENDED || status == LicenseStatus.REVOKED) {
                    log.warn("Blocked write operation [{}] {} for tenant '{}' with {} license", method, requestPath, tenantId, status);
                    SecurityResponseUtils.writeErrorResponse(
                            response,
                            HttpStatus.FORBIDDEN,
                            "Shop license is suspended or revoked. Protected operations are disabled."
                    );
                    return;
                }
            }
        }

        filterChain.doFilter(request, response);
    }
}

