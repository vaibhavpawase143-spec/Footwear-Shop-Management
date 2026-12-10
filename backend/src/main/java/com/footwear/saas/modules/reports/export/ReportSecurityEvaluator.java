package com.footwear.saas.modules.reports.export;

import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.reports.entity.StaffReportPermission;
import com.footwear.saas.modules.reports.repository.StaffReportPermissionRepository;
import com.footwear.saas.multitenancy.TenantContext;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

@Component
public class ReportSecurityEvaluator {

    private final StaffReportPermissionRepository permissionRepository;

    public ReportSecurityEvaluator(StaffReportPermissionRepository permissionRepository) {
        this.permissionRepository = permissionRepository;
    }

    public String resolveAndRequireTenant(UserPrincipal principal) {
        String tenantId = TenantContext.getTenantId();
        if (tenantId == null || tenantId.isBlank()) {
            if (principal != null && principal.getTenantId() != null && !principal.getTenantId().isBlank()) {
                tenantId = principal.getTenantId();
            }
        }
        if (tenantId == null || tenantId.isBlank()) {
            throw new AccessDeniedException("Tenant context is required for report operations");
        }

        // Cross-tenant access validation: Non-super-admins cannot access other tenants
        if (!isSuperAdmin(principal) && principal != null && principal.getTenantId() != null && !principal.getTenantId().isBlank()) {
            if (!tenantId.equals(principal.getTenantId())) {
                throw new AccessDeniedException("Cross-tenant access forbidden: user does not belong to tenant " + tenantId);
            }
        }

        return tenantId;
    }

    public boolean isSuperAdmin(UserPrincipal principal) {
        return principal != null && principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN"));
    }

    public boolean isStaff(UserPrincipal principal) {
        return principal != null && principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_STAFF"));
    }

    public boolean isShopOwnerOrSuperAdmin(UserPrincipal principal) {
        return principal != null && principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SHOP_OWNER") || a.getAuthority().equals("ROLE_SUPER_ADMIN"));
    }

    public void validateExportAccess(String tenantId, UserPrincipal principal, String reportCategory) {
        if (isShopOwnerOrSuperAdmin(principal)) {
            return;
        }

        if (isStaff(principal)) {
            StaffReportPermission perm = permissionRepository.findByTenantIdAndUserId(tenantId, principal.getId()).orElse(null);
            if (perm == null || !Boolean.TRUE.equals(perm.getCanExport())) {
                throw new AccessDeniedException("Staff does not have permission to export reports");
            }

            String cat = reportCategory != null ? reportCategory.toUpperCase() : "SALES";
            switch (cat) {
                case "SALES", "PRODUCTS", "DAILY_SALES", "HOURLY_RUSH", "TREND", "FAST_SLOW", "BRANDS_CATEGORIES", "CUSTOMERS", "RETURNS", "SALESPERSON_PERFORMANCE", "LOCATION_CONSOLIDATION" -> {
                    if (!Boolean.TRUE.equals(perm.getCanViewSales())) {
                        throw new AccessDeniedException("Staff does not have permission to view or export sales reports");
                    }
                }
                case "REGISTER_EOD", "PAYMENTS" -> {
                    if (!Boolean.TRUE.equals(perm.getCanViewCollections())) {
                        throw new AccessDeniedException("Staff does not have permission to view or export register collection reports");
                    }
                }
                case "PURCHASES" -> {
                    if (!Boolean.TRUE.equals(perm.getCanViewPurchases())) {
                        throw new AccessDeniedException("Staff does not have permission to view or export purchase reports");
                    }
                }
                case "UDHARI", "GST", "SCORE", "PROFIT", "EXPENSES", "SUPPLIERS" -> {
                    throw new AccessDeniedException("Staff is not authorized to access restricted owner-level reports: " + cat);
                }
                case "INVENTORY", "LOW_STOCK" -> {
                    // Inventory reports are accessible to staff with canExport permission
                }
                case "CUSTOM" -> {
                    if (!Boolean.TRUE.equals(perm.getCanCreateCustom())) {
                        throw new AccessDeniedException("Staff does not have permission to run or export custom reports");
                    }
                }
                default -> {
                    if (!Boolean.TRUE.equals(perm.getCanViewSales())) {
                        throw new AccessDeniedException("Staff does not have permission to view or export this report category");
                    }
                }
            }
            return;
        }

        throw new AccessDeniedException("User does not have necessary roles or permissions to export reports");
    }

    public String maskPhoneNumberIfRestricted(String phone, UserPrincipal principal) {
        if (phone == null || phone.isBlank()) {
            return "-";
        }
        if (!isStaff(principal)) {
            return phone; // Owners and super admins see full numbers
        }
        // Mask staff view: show first 2 and last 2 digits, mask the middle
        String clean = phone.trim();
        if (clean.length() <= 4) {
            return "****";
        }
        int len = clean.length();
        String prefix = clean.substring(0, 2);
        String suffix = clean.substring(len - 2);
        return prefix + "*".repeat(len - 4) + suffix;
    }
}
