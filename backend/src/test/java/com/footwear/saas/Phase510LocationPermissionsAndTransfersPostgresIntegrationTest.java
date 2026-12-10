package com.footwear.saas;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.catalog.entity.*;
import com.footwear.saas.modules.catalog.repository.*;
import com.footwear.saas.modules.inventory.dto.OpeningStockRequest;
import com.footwear.saas.modules.inventory.service.InventoryService;
import com.footwear.saas.modules.locations.dto.LocationDtos.*;
import com.footwear.saas.modules.locations.service.LocationService;
import com.footwear.saas.modules.locations.service.StockTransferService;
import com.footwear.saas.modules.reports.cache.AnalyticsCacheMetricsSnapshot;
import com.footwear.saas.modules.reports.cache.AnalyticsCacheService;
import com.footwear.saas.modules.reports.entity.StaffReportPermission;
import com.footwear.saas.modules.reports.repository.StaffReportPermissionRepository;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class Phase510LocationPermissionsAndTransfersPostgresIntegrationTest {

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
    @Autowired private StockTransferService stockTransferService;
    @Autowired private StaffReportPermissionRepository staffReportPermissionRepository;
    @Autowired private AnalyticsCacheService cacheService;

    private String tenantId;
    private String ownerToken;
    private String staffToken;
    private User staffUser;
    private LocationDto locA;
    private LocationDto locB;
    private ProductVariant variant;

    @BeforeEach
    void setup() {
        String sfx = UUID.randomUUID().toString().substring(0, 6);
        tenantId = "p510_" + sfx;
        TenantContext.setTenantId(tenantId);

        tenantRepository.save(Tenant.builder()
                .id(tenantId).name("Phase510 Shop " + sfx).subdomain("p510-" + sfx).status("ACTIVE").currency("INR").build());

        Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").build()));
        Role staffRole = roleRepository.findByName("ROLE_STAFF")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_STAFF").build()));

        User owner = userRepository.save(User.builder()
                .tenantId(tenantId).username("ow510_" + sfx).email("ow510_" + sfx + "@shop.com")
                .firstName("Owner").lastName("510").passwordHash("pw").isActive(true).roles(Set.of(ownerRole)).build());
        staffUser = userRepository.save(User.builder()
                .tenantId(tenantId).username("st510_" + sfx).email("st510_" + sfx + "@shop.com")
                .firstName("Staff").lastName("510").passwordHash("pw").isActive(true).roles(Set.of(staffRole)).build());

        ownerToken = "Bearer " + tokenProvider.generateAccessToken(owner);
        staffToken = "Bearer " + tokenProvider.generateAccessToken(staffUser);

        locA = locationService.createLocation(tenantId, CreateLocationRequest.builder()
                .code("LA").name("Location A").locationType("WAREHOUSE").build());
        locB = locationService.createLocation(tenantId, CreateLocationRequest.builder()
                .code("LB").name("Location B").locationType("STORE").build());

        Brand brand = brandRepository.save(Brand.builder().tenantId(tenantId).name("Adidas_" + sfx).code("AD" + sfx).isActive(true).build());
        Category cat = categoryRepository.save(Category.builder().tenantId(tenantId).name("Sports_" + sfx).code("SP" + sfx).isActive(true).build());
        FootwearSizeSystem ss = sizeSystemRepository.findAll().stream().findFirst()
                .orElseGet(() -> sizeSystemRepository.save(FootwearSizeSystem.builder().code("UK_" + sfx).name("UK").region("UK").build()));
        Product prod = productRepository.save(Product.builder()
                .tenantId(tenantId).name("Ultraboost " + sfx).articleNumber("ART510-" + sfx).brand(brand).category(cat).gender("UNISEX").status("ACTIVE").build());
        variant = variantRepository.save(ProductVariant.builder()
                .tenantId(tenantId).product(prod).sizeSystem(ss).sizeValue("10").color("Blue")
                .sku("SKU510-" + sfx).sellingPrice(new BigDecimal("6000.00")).mrp(new BigDecimal("7000.00")).status("ACTIVE").build());

        inventoryService.setOpeningStock(OpeningStockRequest.builder().locationId(locA.getId()).variantId(variant.getId()).quantity(15).build(), "owner");
    }

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("StaffLocationPermission CRUD enforces OWNER/ADMIN RBAC and isolates staff location access")
    void staffLocationPermissionCrud_enforcesRbac() throws Exception {
        staffReportPermissionRepository.save(StaffReportPermission.builder()
                .tenantId(tenantId).userId(staffUser.getId()).canViewSales(true).build());

        StaffLocationPermissionDto req = StaffLocationPermissionDto.builder()
                .userId(staffUser.getId())
                .locationId(locB.getId())
                .build();

        // STAFF cannot modify staff location permissions -> 403
        mockMvc.perform(post("/api/v1/locations/staff-permissions")
                        .header("Authorization", staffToken)
                        .header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());

        // OWNER assigns staff to locB -> 200
        mockMvc.perform(post("/api/v1/locations/staff-permissions")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.locationId").value(locB.getId()));

        mockMvc.perform(get("/api/v1/locations/staff-permissions")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));

        // Staff restricted from locA -> 403
        mockMvc.perform(get("/api/v1/reports/locations/transfers-summary")
                        .param("locationId", locA.getId().toString())
                        .header("Authorization", staffToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isForbidden());

        // OWNER clears restriction -> staff can query locA
        mockMvc.perform(delete("/api/v1/locations/staff-permissions/" + staffUser.getId())
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/reports/locations/transfers-summary")
                        .param("locationId", locA.getId().toString())
                        .header("Authorization", staffToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("StockTransferSummary caches in TIER_OPERATIONAL and StockTransfers Excel/PDF exports return uncached binaries")
    void transferSummaryAndExports_workAndRespectCaching() throws Exception {
        StockTransferDto trf = stockTransferService.createTransfer(tenantId, "owner", CreateStockTransferRequest.builder()
                .sourceLocationId(locA.getId())
                .destinationLocationId(locB.getId())
                .items(List.of(CreateStockTransferItemRequest.builder().variantId(variant.getId()).quantity(4).build()))
                .build());
        stockTransferService.dispatchTransfer(tenantId, trf.getId(), "owner");

        long hitsBefore = getOperationalHits();

        mockMvc.perform(get("/api/v1/reports/locations/transfers-summary")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalTransfers").value(1))
                .andExpect(jsonPath("$.data.inTransitCount").value(1))
                .andExpect(jsonPath("$.data.inTransitUnits").value(4));

        // Second call hits Caffeine cache
        mockMvc.perform(get("/api/v1/reports/locations/transfers-summary")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk());

        assertThat(getOperationalHits()).isGreaterThan(hitsBefore);

        MvcResult xlsx = mockMvc.perform(get("/api/v1/reports/export/stock-transfers/excel")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-cache, no-store, must-revalidate"))
                .andReturn();
        assertThat(new String(xlsx.getResponse().getContentAsByteArray(), 0, 2, StandardCharsets.US_ASCII)).isEqualTo("PK");

        MvcResult pdf = mockMvc.perform(get("/api/v1/reports/export/stock-transfers/pdf")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-cache, no-store, must-revalidate"))
                .andReturn();
        assertThat(new String(pdf.getResponse().getContentAsByteArray(), 0, 4, StandardCharsets.US_ASCII)).isEqualTo("%PDF");
    }

    private long getOperationalHits() {
        AnalyticsCacheMetricsSnapshot snap = cacheService.getMetricsSnapshot();
        if (snap.getTiers() == null || !snap.getTiers().containsKey(AnalyticsCacheService.TIER_OPERATIONAL)) {
            return 0L;
        }
        return snap.getTiers().get(AnalyticsCacheService.TIER_OPERATIONAL).getHitCount();
    }
}
