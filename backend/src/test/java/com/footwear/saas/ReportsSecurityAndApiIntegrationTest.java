package com.footwear.saas;

import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.reports.entity.StaffReportPermission;
import com.footwear.saas.modules.reports.repository.StaffReportPermissionRepository;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Set;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class ReportsSecurityAndApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private StaffReportPermissionRepository permissionRepository;

    private String tenantAToken;
    private String tenantBToken;
    private String staffToken;

    @BeforeEach
    void setUp() {
        Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER").orElseGet(() ->
                roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").build()));
        Role staffRole = roleRepository.findByName("ROLE_STAFF").orElseGet(() ->
                roleRepository.save(Role.builder().name("ROLE_STAFF").build()));

        Tenant tenantA = tenantRepository.findById("ent-shop-1").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("ent-shop-1")
                        .name("Enterprise Shoe Store")
                        .subdomain("ent-shoe")
                        .currency("INR")
                        .timezone("Asia/Kolkata")
                        .status("ACTIVE")
                        .build()));

        Tenant tenantB = tenantRepository.findById("tenant-sec-2").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("tenant-sec-2")
                        .name("Tenant B Footwear")
                        .subdomain("tenant-b")
                        .currency("INR")
                        .timezone("Asia/Kolkata")
                        .status("ACTIVE")
                        .build()));

        User ownerA = userRepository.findByEmail("ent-owner@test.com").orElseGet(() ->
                userRepository.save(User.builder()
                        .tenantId(tenantA.getId())
                        .username("ent-owner")
                        .email("ent-owner@test.com")
                        .passwordHash(passwordEncoder.encode("Owner@123456"))
                        .firstName("Enterprise")
                        .lastName("Owner")
                        .isActive(true)
                        .roles(Set.of(ownerRole))
                        .build()));

        User staffA = userRepository.findByEmail("ent-staff@test.com").orElseGet(() ->
                userRepository.save(User.builder()
                        .tenantId(tenantA.getId())
                        .username("ent-staff")
                        .email("ent-staff@test.com")
                        .passwordHash(passwordEncoder.encode("Staff@123456"))
                        .firstName("Enterprise")
                        .lastName("Staff")
                        .isActive(true)
                        .roles(Set.of(staffRole))
                        .build()));

        User ownerB = userRepository.findByEmail("owner-b-sec@test.com").orElseGet(() ->
                userRepository.save(User.builder()
                        .tenantId(tenantB.getId())
                        .username("owner-b-sec")
                        .email("owner-b-sec@test.com")
                        .passwordHash(passwordEncoder.encode("OwnerB@123456"))
                        .firstName("TenantB")
                        .lastName("Owner")
                        .isActive(true)
                        .roles(Set.of(ownerRole))
                        .build()));

        tenantAToken = "Bearer " + jwtTokenProvider.generateAccessToken(ownerA);
        tenantBToken = "Bearer " + jwtTokenProvider.generateAccessToken(ownerB);
        staffToken = "Bearer " + jwtTokenProvider.generateAccessToken(staffA);
    }

    @Test
    @DisplayName("Security: Unauthenticated request to /api/v1/reports/sales/overview returns 401 Unauthorized")
    void testUnauthenticated_Returns401() throws Exception {
        mockMvc.perform(get("/api/v1/reports/sales/overview"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Security: Client cannot override tenant_id via request parameter (TenantContext enforces tenant A)")
    void testTenantParameterIgnored_EnforcesTenantContext() throws Exception {
        // Attacker with tenant A token attempts to request tenant B data via query param
        mockMvc.perform(get("/api/v1/reports/sales/overview")
                        .param("tenantId", "tenant-sec-2")
                        .header("Authorization", tenantAToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tenantId").value("ent-shop-1")); // Must remain Tenant A!
    }

    @Test
    @DisplayName("API: GET /api/v1/reports/sales/overview returns valid DTO structure with data gap markers")
    void testGetSalesOverview_Success() throws Exception {
        mockMvc.perform(get("/api/v1/reports/sales/overview")
                        .header("Authorization", tenantAToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.grossBillingAmount").exists())
                .andExpect(jsonPath("$.data.netBillingValue").exists())
                .andExpect(jsonPath("$.data.cogsStatus").value("UNSUPPORTED_DATA_GAP"))
                .andExpect(jsonPath("$.data.profitStatus").value("UNSUPPORTED_DATA_GAP"));
    }

    @Test
    @DisplayName("API: GET /api/v1/reports/payments/register-eod returns real tender breakdown and explicit drawer tracking status")
    void testGetRegisterEod_Success() throws Exception {
        mockMvc.perform(get("/api/v1/reports/payments/register-eod")
                        .header("Authorization", tenantAToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.netRecordedCashMovement").exists())
                .andExpect(jsonPath("$.data.netCashInDrawer").exists())
                .andExpect(jsonPath("$.data.cashDrawerTrackingStatus").value("RECORDED_MOVEMENTS_ONLY"))
                .andExpect(jsonPath("$.data.cashDrawerNotice").exists())
                .andExpect(jsonPath("$.data.netUpiSettlement").exists())
                .andExpect(jsonPath("$.data.tenders").isArray());
    }

    @Test
    @DisplayName("Security: Staff role with can_view_collections = false receives cashier-scoped Register EOD")
    void testStaffRegisterEod_CashierScoped() throws Exception {
        mockMvc.perform(get("/api/v1/reports/payments/register-eod")
                        .header("Authorization", staffToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cashierStaffName").value("ent-staff"))
                .andExpect(jsonPath("$.data.netRecordedCashMovement").exists())
                .andExpect(jsonPath("$.data.cashDrawerTrackingStatus").value("RECORDED_MOVEMENTS_ONLY"));
    }

    @Test
    @DisplayName("API: GET /api/v1/reports/sales/hourly-rush returns 24-hour distribution")
    void testGetHourlyRush_Success() throws Exception {
        mockMvc.perform(get("/api/v1/reports/sales/hourly-rush")
                        .header("Authorization", tenantAToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data[0].hourOfDay").exists());
    }

    @Test
    @DisplayName("API: GET /api/v1/reports/sales/velocity returns product sales velocity")
    void testGetProductVelocity_Success() throws Exception {
        mockMvc.perform(get("/api/v1/reports/sales/velocity")
                        .header("Authorization", tenantAToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    @DisplayName("API: GET /api/v1/reports/inventory/summary returns Retail and MRP valuation with gap notice")
    void testGetInventorySummary_Success() throws Exception {
        mockMvc.perform(get("/api/v1/reports/inventory/summary")
                        .header("Authorization", tenantAToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.retailValuationSellingPriceBasis").exists())
                .andExpect(jsonPath("$.data.mrpValuation").exists())
                .andExpect(jsonPath("$.data.costValuationStatus").value("UNSUPPORTED_DATA_GAP"));
    }

    @Test
    @DisplayName("API: GET /api/v1/reports/udhari/summary returns portfolio balance and aging buckets")
    void testGetUdhariSummary_Success() throws Exception {
        mockMvc.perform(get("/api/v1/reports/udhari/summary")
                        .header("Authorization", tenantAToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalOutstandingBalance").exists())
                .andExpect(jsonPath("$.data.agingCurrent0To30Days").exists())
                .andExpect(jsonPath("$.data.aging31To60Days").exists())
                .andExpect(jsonPath("$.data.aging61To90Days").exists())
                .andExpect(jsonPath("$.data.agingOver90Days").exists());
    }

    @Test
    @DisplayName("API: GET /api/v1/reports/gst/overview returns GST configuration and status")
    void testGetGstOverview_Success() throws Exception {
        mockMvc.perform(get("/api/v1/reports/gst/overview")
                        .header("Authorization", tenantAToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalOutputTax").exists());
    }

    @Test
    @DisplayName("Security: Tenant B request returns Tenant B isolated data scope")
    void testTenantB_DataIsolation() throws Exception {
        mockMvc.perform(get("/api/v1/reports/sales/overview")
                        .header("Authorization", tenantBToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tenantId").value("tenant-sec-2"));
    }

    @Test
    @DisplayName("Security: Staff role is restricted from udhari summary without manager/owner role")
    void testStaffUdhariAccess_Restricted() throws Exception {
        mockMvc.perform(get("/api/v1/reports/udhari/summary")
                        .header("Authorization", staffToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Security: Staff role is restricted from sales overview when canViewSales is false")
    void testStaffSalesOverview_RestrictedWhenNoPermission() throws Exception {
        mockMvc.perform(get("/api/v1/reports/sales/overview")
                        .header("Authorization", staffToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Security: Staff role is restricted from custom export when canExport is false")
    void testStaffCustomExport_RestrictedWhenNoPermission() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/reports/custom/export")
                        .header("Authorization", staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dimensions\":[\"DATE\"],\"metrics\":[\"SALES_REVENUE\"],\"dateRange\":\"LAST_30_DAYS\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("API: Shop owner can access sales comparison endpoint with mode and valid metrics")
    void testShopOwner_SalesComparison_Success() throws Exception {
        mockMvc.perform(get("/api/v1/reports/sales/comparison")
                        .header("Authorization", tenantAToken)
                        .param("startDate", "2026-11-01T00:00:00Z")
                        .param("endDate", "2026-11-26T23:59:59Z")
                        .param("comparisonMode", "PREVIOUS_PERIOD")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tenantId").value("ent-shop-1"))
                .andExpect(jsonPath("$.data.comparisonMode").value("PREVIOUS_PERIOD"))
                .andExpect(jsonPath("$.data.grossBilling").exists())
                .andExpect(jsonPath("$.data.grossBilling.currentValue").exists())
                .andExpect(jsonPath("$.data.grossBilling.status").exists())
                .andExpect(jsonPath("$.data.netBillingValue").exists())
                .andExpect(jsonPath("$.data.netBillingSemantics").value("TRANSACTION_PERIOD_NET_BILLING_ACTIVITY"));
    }

    @Test
    @DisplayName("Security: Staff role is restricted from sales comparison when canViewSales is false")
    void testStaffSalesComparison_RestrictedWhenNoPermission() throws Exception {
        mockMvc.perform(get("/api/v1/reports/sales/comparison")
                        .header("Authorization", staffToken)
                        .param("comparisonMode", "PREVIOUS_PERIOD")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Security: Sales comparison endpoint respects tenant isolation for Tenant B")
    void testTenantB_SalesComparison_DataIsolation() throws Exception {
        mockMvc.perform(get("/api/v1/reports/sales/comparison")
                        .header("Authorization", tenantBToken)
                        .param("comparisonMode", "PREVIOUS_PERIOD")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tenantId").value("tenant-sec-2"));
    }

    @Test
    @DisplayName("API: Shop owner can access salesperson performance report with tenant-wide scope")
    void testShopOwner_SalespersonPerformance_Success() throws Exception {
        mockMvc.perform(get("/api/v1/reports/sales/salesperson-performance")
                        .header("Authorization", tenantAToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tenantId").value("ent-shop-1"))
                .andExpect(jsonPath("$.data.scope").value("TENANT_WIDE"))
                .andExpect(jsonPath("$.data.salespersons").isArray())
                .andExpect(jsonPath("$.data.totalAttributedSales").exists())
                .andExpect(jsonPath("$.data.salesOriginReturnSemantics").value("SALES_COHORT_RETURN_RATE"))
                .andExpect(jsonPath("$.data.returnProcessingSemantics").value("OPERATIONAL_WORKLOAD_PROCESSED_BY"));
    }

    @Test
    @DisplayName("Security: Staff role is restricted from salesperson performance when canViewSales is false")
    void testStaffSalespersonPerformance_RestrictedWhenNoPermission() throws Exception {
        mockMvc.perform(get("/api/v1/reports/sales/salesperson-performance")
                        .header("Authorization", staffToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Security: Salesperson performance endpoint respects tenant isolation for Tenant B")
    void testTenantB_SalespersonPerformance_DataIsolation() throws Exception {
        mockMvc.perform(get("/api/v1/reports/sales/salesperson-performance")
                        .header("Authorization", tenantBToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tenantId").value("tenant-sec-2"));
    }

    @Test
    @DisplayName("Security: Staff with canViewSales=true sees only own row and scope is STAFF_SELF with masked leaderboard")
    void testStaffSalespersonPerformance_SelfIsolationWhenPermissionGranted() throws Exception {
        User staffA = userRepository.findByEmail("ent-staff@test.com").orElseThrow();
        StaffReportPermission perm = permissionRepository.findByTenantIdAndUserId("ent-shop-1", staffA.getId())
                .orElseGet(() -> StaffReportPermission.builder()
                        .tenantId("ent-shop-1")
                        .userId(staffA.getId())
                        .build());
        perm.setCanViewSales(true);
        permissionRepository.save(perm);

        try {
            mockMvc.perform(get("/api/v1/reports/sales/salesperson-performance")
                            .header("Authorization", staffToken)
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.tenantId").value("ent-shop-1"))
                    .andExpect(jsonPath("$.data.scope").value("STAFF_SELF"))
                    .andExpect(jsonPath("$.data.topPerformerName").doesNotExist())
                    .andExpect(jsonPath("$.data.topPerformerBilling").doesNotExist());
        } finally {
            perm.setCanViewSales(false);
            permissionRepository.save(perm);
        }
    }

    @Test
    @DisplayName("API: Shop owner can access catalog contribution endpoint with brands, categories and semantics")
    void testShopOwner_CatalogContribution_Success() throws Exception {
        mockMvc.perform(get("/api/v1/reports/catalog/contribution")
                        .header("Authorization", tenantAToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.brands").isArray())
                .andExpect(jsonPath("$.data.categories").isArray())
                .andExpect(jsonPath("$.data.metricSemantics").value("POS_DIRECT_SALES_WITH_SEPARATE_RETURNS_AND_EXCHANGES"))
                .andExpect(jsonPath("$.data.revenueShareStatus").value("ZERO_DENOMINATOR"))
                .andExpect(jsonPath("$.data.unitShareStatus").value("ZERO_DENOMINATOR"));
    }

    @Test
    @DisplayName("Security: Staff role is restricted from catalog contribution when canViewSales is false")
    void testStaffCatalogContribution_RestrictedWhenNoPermission() throws Exception {
        mockMvc.perform(get("/api/v1/reports/catalog/contribution")
                        .header("Authorization", staffToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Security: Staff with canViewSales=true can access catalog contribution")
    void testStaffCatalogContribution_AllowedWhenPermissionGranted() throws Exception {
        User staffA = userRepository.findByEmail("ent-staff@test.com").orElseThrow();
        StaffReportPermission perm = permissionRepository.findByTenantIdAndUserId("ent-shop-1", staffA.getId())
                .orElseGet(() -> StaffReportPermission.builder()
                        .tenantId("ent-shop-1")
                        .userId(staffA.getId())
                        .build());
        perm.setCanViewSales(true);
        permissionRepository.save(perm);

        try {
            mockMvc.perform(get("/api/v1/reports/catalog/contribution")
                            .header("Authorization", staffToken)
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.brands").isArray())
                    .andExpect(jsonPath("$.data.categories").isArray());
        } finally {
            perm.setCanViewSales(false);
            permissionRepository.save(perm);
        }
    }

    @Test
    @DisplayName("API: Catalog contribution rejects reversed date range with 400 Bad Request")
    void testCatalogContribution_InvalidDateRange_ThrowsBadRequest() throws Exception {
        mockMvc.perform(get("/api/v1/reports/catalog/contribution")
                        .header("Authorization", tenantAToken)
                        .param("startDate", "2026-12-01T00:00:00Z")
                        .param("endDate", "2026-11-01T00:00:00Z")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("API: Custom report export maps validation errors to 400 Bad Request instead of 500")
    void testCustomReportExport_ValidationErrors_ReturnBadRequest() throws Exception {
        String invalidPayload = """
                {
                  "dimensions": ["BRAND"],
                  "metrics": ["NET_BILLING"],
                  "dateRange": "THIS_MONTH"
                }
                """;
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/reports/custom/export")
                        .header("Authorization", tenantAToken)
                        .param("format", "EXCEL")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }
}
