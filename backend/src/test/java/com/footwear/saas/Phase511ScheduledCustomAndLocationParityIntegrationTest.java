package com.footwear.saas;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.catalog.entity.*;
import com.footwear.saas.modules.catalog.repository.*;
import com.footwear.saas.modules.inventory.dto.OpeningStockRequest;
import com.footwear.saas.modules.inventory.service.InventoryService;
import com.footwear.saas.modules.locations.dto.LocationDtos.CreateLocationRequest;
import com.footwear.saas.modules.locations.dto.LocationDtos.LocationDto;
import com.footwear.saas.modules.locations.service.LocationService;
import com.footwear.saas.modules.reports.cache.AnalyticsCacheMetricsSnapshot;
import com.footwear.saas.modules.reports.cache.AnalyticsCacheService;
import com.footwear.saas.modules.reports.dto.ScheduledReportExecutionResultDto;
import com.footwear.saas.modules.reports.entity.SavedReport;
import com.footwear.saas.modules.reports.entity.ScheduledReport;
import com.footwear.saas.modules.reports.entity.StaffReportPermission;
import com.footwear.saas.modules.reports.repository.SavedReportRepository;
import com.footwear.saas.modules.reports.repository.ScheduledReportRepository;
import com.footwear.saas.modules.reports.repository.StaffReportPermissionRepository;
import com.footwear.saas.modules.reports.service.ScheduledReportExecutionService;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.multitenancy.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class Phase511ScheduledCustomAndLocationParityIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JwtTokenProvider tokenProvider;
    @Autowired private TenantRepository tenantRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private BrandRepository brandRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private FootwearSizeSystemRepository sizeSystemRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private ProductVariantRepository variantRepository;
    @Autowired private LocationService locationService;
    @Autowired private InventoryService inventoryService;
    @Autowired private SavedReportRepository savedReportRepository;
    @Autowired private ScheduledReportRepository scheduledReportRepository;
    @Autowired private StaffReportPermissionRepository staffReportPermissionRepository;
    @Autowired private ScheduledReportExecutionService executionService;
    @Autowired private AnalyticsCacheService cacheService;

    private String tenantId;
    private String ownerToken;
    private User ownerUser;
    private User staffUser;
    private UserPrincipal ownerPrincipal;
    private UserPrincipal staffPrincipal;
    private LocationDto locA;
    private LocationDto locB;
    private ProductVariant variant;
    private String sfx;

    @BeforeEach
    void setup() {
        sfx = UUID.randomUUID().toString().substring(0, 6);
        tenantId = "p511_" + sfx;
        TenantContext.setTenantId(tenantId);

        tenantRepository.save(Tenant.builder()
                .id(tenantId).name("Phase511 Shop " + sfx).subdomain("p511-" + sfx).status("ACTIVE").currency("INR").build());

        Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").build()));
        Role staffRole = roleRepository.findByName("ROLE_STAFF")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_STAFF").build()));

        ownerUser = userRepository.save(User.builder()
                .tenantId(tenantId).username("ow511_" + sfx).email("ow511_" + sfx + "@shop.com")
                .firstName("Owner").lastName("511").passwordHash("pw").isActive(true).roles(Set.of(ownerRole)).build());
        staffUser = userRepository.save(User.builder()
                .tenantId(tenantId).username("st511_" + sfx).email("st511_" + sfx + "@shop.com")
                .firstName("Staff").lastName("511").passwordHash("pw").isActive(true).roles(Set.of(staffRole)).build());

        ownerPrincipal = UserPrincipal.create(ownerUser);
        staffPrincipal = UserPrincipal.create(staffUser);
        ownerToken = "Bearer " + tokenProvider.generateAccessToken(ownerUser);

        locA = locationService.createLocation(tenantId, CreateLocationRequest.builder()
                .code("LA").name("Warehouse A").locationType("WAREHOUSE").build());
        locB = locationService.createLocation(tenantId, CreateLocationRequest.builder()
                .code("LB").name("Store B").locationType("STORE").build());

        Brand brand = brandRepository.save(Brand.builder().tenantId(tenantId).name("Puma_" + sfx).code("PM" + sfx).isActive(true).build());
        Category cat = categoryRepository.save(Category.builder().tenantId(tenantId).name("Running_" + sfx).code("RN" + sfx).isActive(true).build());
        FootwearSizeSystem ss = sizeSystemRepository.findAll().stream().findFirst()
                .orElseGet(() -> sizeSystemRepository.save(FootwearSizeSystem.builder().code("UK_" + sfx).name("UK").region("UK").build()));
        Product prod = productRepository.save(Product.builder()
                .tenantId(tenantId).name("Velocity " + sfx).articleNumber("ART511-" + sfx).brand(brand).category(cat).gender("UNISEX").status("ACTIVE").build());
        variant = variantRepository.save(ProductVariant.builder()
                .tenantId(tenantId).product(prod).sizeSystem(ss).sizeValue("9").color("Black")
                .sku("SKU511-" + sfx).barcode("BC511-" + sfx)
                .sellingPrice(new BigDecimal("4500.00")).mrp(new BigDecimal("5000.00")).status("ACTIVE").build());

        // locA has healthy stock (15 > threshold 5), locB has low stock (2 <= threshold 5)
        inventoryService.setOpeningStock(OpeningStockRequest.builder()
                .locationId(locA.getId()).variantId(variant.getId()).quantity(15).lowStockThreshold(5).build(), "owner");
        inventoryService.setOpeningStock(OpeningStockRequest.builder()
                .locationId(locB.getId()).variantId(variant.getId()).quantity(2).lowStockThreshold(5).build(), "owner");
    }

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("Scheduled CUSTOM report executes SavedReport.queryConfig (PDF & EXCEL) and enforces canCreateCustom RBAC")
    void scheduledCustomReport_executesAndEnforcesRbac() throws Exception {
        String queryJson = "{\"name\":\"Brand Sales\",\"category\":\"SALES\",\"dimensions\":[\"BRAND\"],\"metrics\":[\"UNITS_SOLD\",\"ITEM_NET_SALES\"],\"dateRange\":\"LAST_30_DAYS\"}";
        SavedReport savedReport = savedReportRepository.save(SavedReport.builder()
                .tenantId(tenantId)
                .name("Brand Sales Custom " + sfx)
                .category("CUSTOM")
                .queryConfig(queryJson)
                .chartType("TABLE")
                .createdBy(ownerUser.getUsername())
                .build());

        ScheduledReport pdfSchedule = scheduledReportRepository.save(ScheduledReport.builder()
                .tenantId(tenantId)
                .report(savedReport)
                .reportName(savedReport.getName())
                .frequency("DAILY")
                .deliveryTimeIst("09:00")
                .recipientEmail("owner@shop.com")
                .exportFormat("PDF")
                .isActive(true)
                .nextRunAt(Instant.now())
                .createdBy(ownerUser.getUsername())
                .build());

        ScheduledReportExecutionResultDto pdfResult = executionService.executeScheduleNow(pdfSchedule.getId(), ownerPrincipal);
        assertThat(pdfResult.getStatus()).isEqualTo("SUCCESS");

        ScheduledReport excelSchedule = scheduledReportRepository.save(ScheduledReport.builder()
                .tenantId(tenantId)
                .report(savedReport)
                .reportName(savedReport.getName())
                .frequency("WEEKLY")
                .deliveryTimeIst("10:00")
                .recipientEmail("owner@shop.com")
                .exportFormat("EXCEL")
                .isActive(true)
                .nextRunAt(Instant.now())
                .createdBy(ownerUser.getUsername())
                .build());

        ScheduledReportExecutionResultDto excelResult = executionService.executeScheduleNow(excelSchedule.getId(), ownerPrincipal);
        assertThat(excelResult.getStatus()).isEqualTo("SUCCESS");

        // Staff without canCreateCustom is denied (FAILED status)
        staffReportPermissionRepository.save(StaffReportPermission.builder()
                .tenantId(tenantId).userId(staffUser.getId())
                .canExport(true).canCreateCustom(false).build());
        ScheduledReportExecutionResultDto deniedResult = executionService.executeScheduleNow(pdfSchedule.getId(), staffPrincipal);
        assertThat(deniedResult.getStatus()).isEqualTo("FAILED");
    }

    @Test
    @DisplayName("POS lookup & search and Inventory endpoints respect optional locationId filtering")
    void posAndInventoryEndpoints_filterByLocationId() throws Exception {
        // POS lookup by barcode at locA -> 15, locB -> 2
        mockMvc.perform(get("/api/v1/pos/lookup")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId)
                        .param("code", variant.getBarcode())
                        .param("locationId", String.valueOf(locA.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.availableStock").value(15));

        mockMvc.perform(get("/api/v1/pos/lookup")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId)
                        .param("code", variant.getBarcode())
                        .param("locationId", String.valueOf(locB.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.availableStock").value(2));

        // POS search at locB -> 2
        mockMvc.perform(get("/api/v1/pos/products/search")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId)
                        .param("query", "SKU511-" + sfx)
                        .param("locationId", String.valueOf(locB.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].availableStock").value(2));

        // Inventory low-stock: empty for locA, present for locB
        mockMvc.perform(get("/api/v1/inventory/low-stock")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locA.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));

        mockMvc.perform(get("/api/v1/inventory/low-stock")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locB.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].quantity").value(2));

        // Inventory summary for locB -> totalStockUnits = 2
        mockMvc.perform(get("/api/v1/inventory/summary")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locB.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalStockUnits").value(2));
    }

    @Test
    @DisplayName("Operational alerts accept optional locationId and partition Caffeine TIER_OPERATIONAL cache keys")
    void operationalAlerts_filterByLocationIdAndCacheByLocationScope() throws Exception {
        AnalyticsCacheMetricsSnapshot before = cacheService.getMetricsSnapshot();

        // First call for locB -> miss, returns LOW_STOCK alert for locB
        mockMvc.perform(get("/api/v1/reports/alerts")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locB.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());

        // Second call for locB -> cache hit
        mockMvc.perform(get("/api/v1/reports/alerts")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locB.getId())))
                .andExpect(status().isOk());

        AnalyticsCacheMetricsSnapshot afterLocB = cacheService.getMetricsSnapshot();
        long beforeHits = before.getTiers().get(AnalyticsCacheService.TIER_OPERATIONAL).getHitCount();
        long afterLocBHits = afterLocB.getTiers().get(AnalyticsCacheService.TIER_OPERATIONAL).getHitCount();
        long afterLocBMisses = afterLocB.getTiers().get(AnalyticsCacheService.TIER_OPERATIONAL).getMissCount();
        assertThat(afterLocBHits).isGreaterThan(beforeHits);

        // Call for locA -> separate locationScope key, does not reuse locB cached entry (triggers a miss)
        mockMvc.perform(get("/api/v1/reports/alerts")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locA.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value("ALL_METRICS_NOMINAL"));

        AnalyticsCacheMetricsSnapshot afterLocA = cacheService.getMetricsSnapshot();
        long afterLocAMisses = afterLocA.getTiers().get(AnalyticsCacheService.TIER_OPERATIONAL).getMissCount();
        assertThat(afterLocAMisses).isGreaterThan(afterLocBMisses);
    }
}
