package com.footwear.saas;

import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.reports.cache.AnalyticsCacheMetricsSnapshot;
import com.footwear.saas.modules.reports.cache.AnalyticsCacheService;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class Phase58AnalyticsPostgresIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtTokenProvider tokenProvider;
    @Autowired private TenantRepository tenantRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private StaffReportPermissionRepository permissionRepository;
    @Autowired private AnalyticsCacheService cacheService;

    private String tenantId;
    private User staffUser;
    private String superAdminToken;
    private String ownerToken;
    private String staffToken;

    @BeforeEach
    void setup() {
        String sfx = UUID.randomUUID().toString().substring(0, 6);
        tenantId = "p58_t_" + sfx;

        tenantRepository.save(Tenant.builder()
                .id(tenantId)
                .name("Phase58 Shop " + sfx)
                .subdomain("p58-" + sfx)
                .status("ACTIVE")
                .currency("INR")
                .build());

        Role superRole = roleRepository.findByName("ROLE_SUPER_ADMIN")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SUPER_ADMIN").build()));
        Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").build()));
        Role staffRole = roleRepository.findByName("ROLE_STAFF")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_STAFF").build()));

        User superAdmin = userRepository.save(User.builder()
                .tenantId(tenantId).username("sa58_" + sfx).email("sa58_" + sfx + "@sys.com")
                .firstName("Super").lastName("Admin").passwordHash("pw").isActive(true).roles(Set.of(superRole)).build());
        User owner = userRepository.save(User.builder()
                .tenantId(tenantId).username("ow58_" + sfx).email("ow58_" + sfx + "@shop.com")
                .firstName("Shop").lastName("Owner").passwordHash("pw").isActive(true).roles(Set.of(ownerRole)).build());
        staffUser = userRepository.save(User.builder()
                .tenantId(tenantId).username("st58_" + sfx).email("st58_" + sfx + "@shop.com")
                .firstName("Shop").lastName("Staff").passwordHash("pw").isActive(true).roles(Set.of(staffRole)).build());

        superAdminToken = "Bearer " + tokenProvider.generateAccessToken(superAdmin);
        ownerToken = "Bearer " + tokenProvider.generateAccessToken(owner);
        staffToken = "Bearer " + tokenProvider.generateAccessToken(staffUser);
    }

    @Test
    @DisplayName("Platform consolidation Excel & PDF exports allow SUPER_ADMIN and reject SHOP_OWNER/STAFF with 403")
    void platformConsolidationExport_strictlyEnforcesSuperAdmin() throws Exception {
        MvcResult xlsx = mockMvc.perform(get("/api/v1/reports/export/platform-consolidation/excel")
                        .header("Authorization", superAdminToken))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-cache, no-store, must-revalidate"))
                .andReturn();
        byte[] xlsxBytes = xlsx.getResponse().getContentAsByteArray();
        assertThat(xlsxBytes.length).isGreaterThan(100);
        assertThat(new String(xlsxBytes, 0, 2, StandardCharsets.US_ASCII)).isEqualTo("PK");

        MvcResult pdf = mockMvc.perform(get("/api/v1/reports/export/platform-consolidation/pdf")
                        .header("Authorization", superAdminToken))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-cache, no-store, must-revalidate"))
                .andReturn();
        byte[] pdfBytes = pdf.getResponse().getContentAsByteArray();
        assertThat(new String(pdfBytes, 0, 4, StandardCharsets.US_ASCII)).isEqualTo("%PDF");

        mockMvc.perform(get("/api/v1/reports/export/platform-consolidation/excel")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/reports/export/platform-consolidation/pdf")
                        .header("Authorization", staffToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Staff performance & contribution exports enforce staff export permissions")
    void staffAndContributionExports_enforceStaffPermissions() throws Exception {
        // Owner succeeds
        MvcResult staffXlsx = mockMvc.perform(get("/api/v1/reports/export/staff-performance/excel")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(new String(staffXlsx.getResponse().getContentAsByteArray(), 0, 2, StandardCharsets.US_ASCII)).isEqualTo("PK");

        MvcResult contribPdf = mockMvc.perform(get("/api/v1/reports/export/contribution/pdf")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(new String(contribPdf.getResponse().getContentAsByteArray(), 0, 4, StandardCharsets.US_ASCII)).isEqualTo("%PDF");

        // Staff without permission -> 403
        mockMvc.perform(get("/api/v1/reports/export/staff-performance/excel")
                        .header("Authorization", staffToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isForbidden());

        // Grant staff export + sales permission -> 200
        permissionRepository.save(StaffReportPermission.builder()
                .tenantId(tenantId)
                .userId(staffUser.getId())
                .canViewSales(true)
                .canExport(true)
                .build());

        mockMvc.perform(get("/api/v1/reports/export/staff-performance/pdf")
                        .header("Authorization", staffToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Operational alerts endpoint enforces RBAC and populates Caffeine operational tier")
    void operationalAlerts_enforcesRbacAndUsesCaffeineCache() throws Exception {
        mockMvc.perform(get("/api/v1/reports/alerts")
                        .header("Authorization", staffToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isForbidden());

        long hitsBefore = getOperationalHits();

        mockMvc.perform(get("/api/v1/reports/alerts")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").exists());

        mockMvc.perform(get("/api/v1/reports/alerts")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk());

        long hitsAfter = getOperationalHits();
        assertThat(hitsAfter).isGreaterThan(hitsBefore);
    }

    private long getOperationalHits() {
        AnalyticsCacheMetricsSnapshot snap = cacheService.getMetricsSnapshot();
        if (snap.getTiers() == null || !snap.getTiers().containsKey(AnalyticsCacheService.TIER_OPERATIONAL)) {
            return 0L;
        }
        return snap.getTiers().get(AnalyticsCacheService.TIER_OPERATIONAL).getHitCount();
    }
}
