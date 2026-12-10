package com.footwear.saas.modules.reports.cache;

import com.footwear.saas.modules.auth.security.UserPrincipal;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

/**
 * Builds canonical, tenant-isolated, user-scope-separated, SHA-256 parameter-hashed cache keys.
 */
@Component
public class AnalyticsCacheKeyBuilder {

    public static final String SCHEMA_VERSION = "v1";
    public static final ZoneId ASIA_KOLKATA = ZoneId.of("Asia/Kolkata");

    private final TenantDomainGenerationRegistry generationRegistry;

    public AnalyticsCacheKeyBuilder(TenantDomainGenerationRegistry generationRegistry) {
        this.generationRegistry = generationRegistry;
    }

    public String buildKey(
            String tenantId,
            String endpoint,
            UserPrincipal principal,
            Set<CacheDomain> domains,
            Map<String, Object> normalizedParams
    ) {
        return buildKey(tenantId, endpoint, principal, null, domains, normalizedParams);
    }

    public String buildKey(
            String tenantId,
            String endpoint,
            UserPrincipal principal,
            String locationScope,
            Set<CacheDomain> domains,
            Map<String, Object> normalizedParams
    ) {
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("Tenant ID is required for analytics cache key");
        }
        String scope = resolveUserScope(principal);
        if (locationScope != null && !locationScope.isBlank()) {
            scope = scope + ":" + locationScope;
        }
        String domainVersions = generationRegistry.buildDomainVersionsSegment(tenantId, domains);
        String paramHash = hashNormalizedParams(normalizedParams);
        return SCHEMA_VERSION + ":" + tenantId + ":" + endpoint + ":" + scope + ":" + domainVersions + ":" + paramHash;
    }

    public String resolveUserScope(UserPrincipal principal) {
        if (principal == null) {
            return "SYSTEM:0";
        }
        boolean isSuperAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SUPER_ADMIN".equals(a.getAuthority()));
        if (isSuperAdmin) {
            return "SUPER_ADMIN:" + principal.getId();
        }
        boolean isOwner = principal.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SHOP_OWNER".equals(a.getAuthority()));
        if (isOwner) {
            return "SHOP_OWNER:" + principal.getId();
        }
        return "STAFF:" + principal.getId();
    }

    public String hashNormalizedParams(Map<String, Object> params) {
        TreeMap<String, String> sorted = new TreeMap<>();
        if (params != null) {
            for (Map.Entry<String, Object> entry : params.entrySet()) {
                sorted.put(entry.getKey(), canonicalizeValue(entry.getValue()));
            }
        }
        StringBuilder canonical = new StringBuilder();
        for (Map.Entry<String, String> entry : sorted.entrySet()) {
            canonical.append(entry.getKey()).append('=').append(entry.getValue()).append('&');
        }
        return sha256Hex(canonical.toString());
    }

    public boolean isHistoricalRange(Instant endDate, Instant now) {
        if (endDate == null) {
            return false;
        }
        LocalDate todayIst = now.atZone(ASIA_KOLKATA).toLocalDate();
        Instant todayStartIst = todayIst.atStartOfDay(ASIA_KOLKATA).toInstant();
        return !endDate.isAfter(todayStartIst);
    }

    private String canonicalizeValue(Object val) {
        if (val == null) {
            return "null";
        }
        if (val instanceof Collection<?> col) {
            List<String> items = new ArrayList<>();
            for (Object o : col) {
                items.add(String.valueOf(o));
            }
            Collections.sort(items);
            return "[" + String.join(",", items) + "]";
        }
        return String.valueOf(val);
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }
}
