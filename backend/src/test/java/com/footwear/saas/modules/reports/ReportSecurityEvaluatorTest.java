package com.footwear.saas.modules.reports;

import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.reports.entity.StaffReportPermission;
import com.footwear.saas.modules.reports.export.ReportSecurityEvaluator;
import com.footwear.saas.modules.reports.repository.StaffReportPermissionRepository;
import com.footwear.saas.multitenancy.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportSecurityEvaluatorTest {

    private static final String TENANT_A = "shop-alpha";
    private static final String TENANT_B = "shop-beta";

    @Mock
    private StaffReportPermissionRepository permissionRepository;

    private ReportSecurityEvaluator evaluator;
    private UserPrincipal ownerAlpha;
    private UserPrincipal superAdmin;
    private UserPrincipal staffAlpha;
    private UserPrincipal ownerBeta;

    @BeforeEach
    void setUp() {
        evaluator = new ReportSecurityEvaluator(permissionRepository);

        ownerAlpha = new UserPrincipal(
                101L, TENANT_A, "owner-alpha", "owner@alpha.com", "pass", true, true,
                List.of(new SimpleGrantedAuthority("ROLE_SHOP_OWNER"))
        );

        superAdmin = new UserPrincipal(
                999L, null, "superadmin", "admin@saas.com", "pass", true, true,
                List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))
        );

        staffAlpha = new UserPrincipal(
                201L, TENANT_A, "staff-alpha", "staff@alpha.com", "pass", true, true,
                List.of(new SimpleGrantedAuthority("ROLE_STAFF"))
        );

        ownerBeta = new UserPrincipal(
                301L, TENANT_B, "owner-beta", "owner@beta.com", "pass", true, true,
                List.of(new SimpleGrantedAuthority("ROLE_SHOP_OWNER"))
        );

        TenantContext.setTenantId(TENANT_A);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    // =========================================================================
    // 1. TENANT RESOLUTION & CROSS-TENANT PREVENTION
    // =========================================================================

    @Test
    @DisplayName("Tenant Resolution: Resolves tenant from TenantContext for authorized owner")
    void testResolveTenant_SuccessForOwner() {
        String resolved = evaluator.resolveAndRequireTenant(ownerAlpha);
        assertThat(resolved).isEqualTo(TENANT_A);
    }

    @Test
    @DisplayName("Tenant Resolution: Super admin can access any tenant")
    void testResolveTenant_SuccessForSuperAdmin() {
        String resolved = evaluator.resolveAndRequireTenant(superAdmin);
        assertThat(resolved).isEqualTo(TENANT_A);
    }

    @Test
    @DisplayName("Cross-Tenant Prevention: Owner from Tenant B cannot access Tenant A")
    void testResolveTenant_CrossTenantAttemptDenied() {
        assertThatThrownBy(() -> evaluator.resolveAndRequireTenant(ownerBeta))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Cross-tenant access forbidden");
    }

    @Test
    @DisplayName("Policy: Shop Owner cannot override tenant ID")
    void testShopOwnerCannotOverrideTenant() {
        TenantContext.setTenantId(TENANT_B);
        assertThatThrownBy(() -> evaluator.resolveAndRequireTenant(ownerAlpha))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Cross-tenant access forbidden");
    }

    @Test
    @DisplayName("Policy: Staff cannot override tenant ID")
    void testStaffCannotOverrideTenant() {
        TenantContext.setTenantId(TENANT_B);
        assertThatThrownBy(() -> evaluator.resolveAndRequireTenant(staffAlpha))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Cross-tenant access forbidden");
    }

    @Test
    @DisplayName("Policy: Super Admin must operate through authorized tenant selection")
    void testSuperAdminRequiresAuthorizedTenant() {
        TenantContext.clear();
        assertThatThrownBy(() -> evaluator.resolveAndRequireTenant(superAdmin))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Tenant context is required");

        TenantContext.setTenantId(TENANT_B);
        String resolved = evaluator.resolveAndRequireTenant(superAdmin);
        assertThat(resolved).isEqualTo(TENANT_B);
    }

    @Test
    @DisplayName("Tenant Resolution: Fails when no tenant context or principal tenant is set")
    void testResolveTenant_FailsWhenTenantMissing() {
        TenantContext.clear();
        UserPrincipal headlessUser = new UserPrincipal(
                500L, null, "headless", "headless@saas.com", "pass", true, true,
                List.of(new SimpleGrantedAuthority("ROLE_SHOP_OWNER"))
        );

        assertThatThrownBy(() -> evaluator.resolveAndRequireTenant(headlessUser))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Tenant context is required");
    }

    // =========================================================================
    // 2. SHOP OWNER & SUPER ADMIN ACCESS
    // =========================================================================

    @Test
    @DisplayName("Owner Access: Allowed for all report categories without requiring StaffReportPermission")
    void testOwnerAccess_AllowedForAllCategories() {
        evaluator.validateExportAccess(TENANT_A, ownerAlpha, "SALES");
        evaluator.validateExportAccess(TENANT_A, ownerAlpha, "UDHARI");
        evaluator.validateExportAccess(TENANT_A, ownerAlpha, "GST");
        evaluator.validateExportAccess(TENANT_A, ownerAlpha, "REGISTER_EOD");
        evaluator.validateExportAccess(TENANT_A, ownerAlpha, "PURCHASES");
    }

    @Test
    @DisplayName("Super Admin Access: Allowed for all report categories")
    void testSuperAdminAccess_AllowedForAllCategories() {
        evaluator.validateExportAccess(TENANT_A, superAdmin, "SALES");
        evaluator.validateExportAccess(TENANT_A, superAdmin, "UDHARI");
        evaluator.validateExportAccess(TENANT_A, superAdmin, "GST");
    }

    // =========================================================================
    // 3. STAFF PERMISSION CHECKS
    // =========================================================================

    @Test
    @DisplayName("Staff Permissions: Denied when canExport is false")
    void testStaff_DeniedWhenCanExportFalse() {
        StaffReportPermission perm = StaffReportPermission.builder()
                .tenantId(TENANT_A)
                .userId(staffAlpha.getId())
                .canExport(false)
                .canViewSales(true)
                .build();
        when(permissionRepository.findByTenantIdAndUserId(TENANT_A, staffAlpha.getId()))
                .thenReturn(Optional.of(perm));

        assertThatThrownBy(() -> evaluator.validateExportAccess(TENANT_A, staffAlpha, "SALES"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Staff does not have permission to export reports");
    }

    @Test
    @DisplayName("Staff Permissions: Denied when no permission record exists in database")
    void testStaff_DeniedWhenNoPermissionRecord() {
        when(permissionRepository.findByTenantIdAndUserId(TENANT_A, staffAlpha.getId()))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> evaluator.validateExportAccess(TENANT_A, staffAlpha, "SALES"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Staff does not have permission to export reports");
    }

    @Test
    @DisplayName("Staff Permissions: Denied for Sales when canViewSales is false")
    void testStaff_DeniedSalesWhenCanViewSalesFalse() {
        StaffReportPermission perm = StaffReportPermission.builder()
                .tenantId(TENANT_A)
                .userId(staffAlpha.getId())
                .canExport(true)
                .canViewSales(false)
                .build();
        when(permissionRepository.findByTenantIdAndUserId(TENANT_A, staffAlpha.getId()))
                .thenReturn(Optional.of(perm));

        assertThatThrownBy(() -> evaluator.validateExportAccess(TENANT_A, staffAlpha, "SALES"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Staff does not have permission to view or export sales reports");
    }

    @Test
    @DisplayName("Staff Permissions: Denied for Register EOD when canViewCollections is false")
    void testStaff_DeniedRegisterEodWhenCanViewCollectionsFalse() {
        StaffReportPermission perm = StaffReportPermission.builder()
                .tenantId(TENANT_A)
                .userId(staffAlpha.getId())
                .canExport(true)
                .canViewSales(true)
                .canViewCollections(false)
                .build();
        when(permissionRepository.findByTenantIdAndUserId(TENANT_A, staffAlpha.getId()))
                .thenReturn(Optional.of(perm));

        assertThatThrownBy(() -> evaluator.validateExportAccess(TENANT_A, staffAlpha, "REGISTER_EOD"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Staff does not have permission to view or export register collection reports");
    }

    @Test
    @DisplayName("Staff Permissions: Allowed for Register EOD when canViewCollections is true")
    void testStaff_AllowedRegisterEodWhenCanViewCollectionsTrue() {
        StaffReportPermission perm = StaffReportPermission.builder()
                .tenantId(TENANT_A)
                .userId(staffAlpha.getId())
                .canExport(true)
                .canViewCollections(true)
                .build();
        when(permissionRepository.findByTenantIdAndUserId(TENANT_A, staffAlpha.getId()))
                .thenReturn(Optional.of(perm));

        evaluator.validateExportAccess(TENANT_A, staffAlpha, "REGISTER_EOD");
        evaluator.validateExportAccess(TENANT_A, staffAlpha, "PAYMENTS");
    }

    @Test
    @DisplayName("Staff Owner-Only Protection: Unconditionally denied for UDHARI, GST, PURCHASES")
    void testStaff_DeniedOwnerOnlyReports() {
        StaffReportPermission perm = StaffReportPermission.builder()
                .tenantId(TENANT_A)
                .userId(staffAlpha.getId())
                .canExport(true)
                .canViewSales(true)
                .canViewCollections(true)
                .build();
        when(permissionRepository.findByTenantIdAndUserId(TENANT_A, staffAlpha.getId()))
                .thenReturn(Optional.of(perm));

        assertThatThrownBy(() -> evaluator.validateExportAccess(TENANT_A, staffAlpha, "UDHARI"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Staff is not authorized to access restricted owner-level reports: UDHARI");

        assertThatThrownBy(() -> evaluator.validateExportAccess(TENANT_A, staffAlpha, "GST"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Staff is not authorized to access restricted owner-level reports: GST");

        assertThatThrownBy(() -> evaluator.validateExportAccess(TENANT_A, staffAlpha, "PURCHASES"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Staff does not have permission to view or export purchase reports");
    }

    // =========================================================================
    // 4. PHONE NUMBER MASKING
    // =========================================================================

    @Test
    @DisplayName("Phone Masking: Staff views masked phone numbers, Owner views full numbers")
    void testPhoneMasking() {
        String fullPhone = "9876543210";
        assertThat(evaluator.maskPhoneNumberIfRestricted(fullPhone, staffAlpha)).isEqualTo("98******10");
        assertThat(evaluator.maskPhoneNumberIfRestricted(fullPhone, ownerAlpha)).isEqualTo("9876543210");
        assertThat(evaluator.maskPhoneNumberIfRestricted(fullPhone, superAdmin)).isEqualTo("9876543210");
        assertThat(evaluator.maskPhoneNumberIfRestricted("1234", staffAlpha)).isEqualTo("****");
        assertThat(evaluator.maskPhoneNumberIfRestricted(null, staffAlpha)).isEqualTo("-");
    }
}
