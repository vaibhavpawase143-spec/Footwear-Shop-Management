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
import com.footwear.saas.modules.inventory.dto.StockInRequest;
import com.footwear.saas.modules.inventory.service.InventoryService;
import com.footwear.saas.modules.locations.dto.LocationDtos.CreateLocationRequest;
import com.footwear.saas.modules.locations.dto.LocationDtos.LocationDto;
import com.footwear.saas.modules.locations.dto.LocationDtos.StaffLocationPermissionDto;
import com.footwear.saas.modules.locations.service.LocationService;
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
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class Phase512OperationalLocationRbacAndExportParityIntegrationTest {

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
    @Autowired private StaffReportPermissionRepository staffReportPermissionRepository;

    private String tenantId;
    private String ownerToken;
    private String staffToken;
    private User staffUser;
    private LocationDto locA;
    private LocationDto locB;
    private ProductVariant variant;
    private String sfx;

    @BeforeEach
    void setup() {
        sfx = UUID.randomUUID().toString().substring(0, 6);
        tenantId = "p512_" + sfx;
        TenantContext.setTenantId(tenantId);

        tenantRepository.save(Tenant.builder()
                .id(tenantId).name("Phase512 Shop " + sfx).subdomain("p512-" + sfx).status("ACTIVE").currency("INR").build());

        Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").build()));
        Role staffRole = roleRepository.findByName("ROLE_STAFF")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_STAFF").build()));

        User ownerUser = userRepository.save(User.builder()
                .tenantId(tenantId).username("ow512_" + sfx).email("ow512_" + sfx + "@shop.com")
                .firstName("Owner").lastName("512").passwordHash("pw").isActive(true).roles(Set.of(ownerRole)).build());
        staffUser = userRepository.save(User.builder()
                .tenantId(tenantId).username("st512_" + sfx).email("st512_" + sfx + "@shop.com")
                .firstName("Staff").lastName("512").passwordHash("pw").isActive(true).roles(Set.of(staffRole)).build());

        ownerToken = "Bearer " + tokenProvider.generateAccessToken(ownerUser);
        staffToken = "Bearer " + tokenProvider.generateAccessToken(staffUser);

        locA = locationService.createLocation(tenantId, CreateLocationRequest.builder()
                .code("LA").name("Warehouse A").locationType("WAREHOUSE").build());
        locB = locationService.createLocation(tenantId, CreateLocationRequest.builder()
                .code("LB").name("Store B").locationType("STORE").build());

        Brand brand = brandRepository.save(Brand.builder().tenantId(tenantId).name("Nike_" + sfx).code("NK" + sfx).isActive(true).build());
        Category cat = categoryRepository.save(Category.builder().tenantId(tenantId).name("Sneakers_" + sfx).code("SN" + sfx).isActive(true).build());
        FootwearSizeSystem ss = sizeSystemRepository.findAll().stream().findFirst()
                .orElseGet(() -> sizeSystemRepository.save(FootwearSizeSystem.builder().code("UK_" + sfx).name("UK").region("UK").build()));
        Product prod = productRepository.save(Product.builder()
                .tenantId(tenantId).name("AirMax " + sfx).articleNumber("ART512-" + sfx).brand(brand).category(cat).gender("UNISEX").status("ACTIVE").build());
        variant = variantRepository.save(ProductVariant.builder()
                .tenantId(tenantId).product(prod).sizeSystem(ss).sizeValue("10").color("White")
                .sku("SKU512-" + sfx).barcode("BC512-" + sfx)
                .sellingPrice(new BigDecimal("5500.00")).mrp(new BigDecimal("6000.00")).status("ACTIVE").build());

        inventoryService.setOpeningStock(OpeningStockRequest.builder()
                .locationId(locA.getId()).variantId(variant.getId()).quantity(15).lowStockThreshold(5).build(), "owner");
        inventoryService.setOpeningStock(OpeningStockRequest.builder()
                .locationId(locB.getId()).variantId(variant.getId()).quantity(2).lowStockThreshold(5).build(), "owner");

        // Restrict staffUser exclusively to locB
        locationService.saveStaffLocationPermission(tenantId, StaffLocationPermissionDto.builder()
                .userId(staffUser.getId())
                .locationId(locB.getId())
                .build());
    }

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("StaffLocationPermission blocks unassigned locationId and auto-scopes null locationId in POS & Inventory")
    void staffLocationPermission_enforcedAcrossPosAndInventory() throws Exception {
        // POS lookup for unassigned locA -> 403
        mockMvc.perform(get("/api/v1/pos/lookup")
                        .header("Authorization", staffToken)
                        .header("X-Tenant-ID", tenantId)
                        .param("code", variant.getBarcode())
                        .param("locationId", String.valueOf(locA.getId())))
                .andExpect(status().isForbidden());

        // POS search for unassigned locA -> 403
        mockMvc.perform(get("/api/v1/pos/products/search")
                        .header("Authorization", staffToken)
                        .header("X-Tenant-ID", tenantId)
                        .param("query", "SKU512")
                        .param("locationId", String.valueOf(locA.getId())))
                .andExpect(status().isForbidden());

        // POS lookup without locationId -> auto-scoped to assigned locB (availableStock = 2)
        mockMvc.perform(get("/api/v1/pos/lookup")
                        .header("Authorization", staffToken)
                        .header("X-Tenant-ID", tenantId)
                        .param("code", variant.getBarcode()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.availableStock").value(2));

        // Inventory summary for unassigned locA -> 403
        mockMvc.perform(get("/api/v1/inventory/summary")
                        .header("Authorization", staffToken)
                        .header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locA.getId())))
                .andExpect(status().isForbidden());

        // Inventory summary without locationId -> auto-scoped to assigned locB (totalStockUnits = 2)
        mockMvc.perform(get("/api/v1/inventory/summary")
                        .header("Authorization", staffToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalStockUnits").value(2));

        // Inventory stock-in for unassigned locA -> 403
        StockInRequest stockInReq = StockInRequest.builder()
                .variantId(variant.getId())
                .locationId(locA.getId())
                .quantity(5)
                .reason("Restock test")
                .build();
        mockMvc.perform(post("/api/v1/inventory/stock-in")
                        .header("Authorization", staffToken)
                        .header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(stockInReq)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Sales, Inventory & Register EOD Excel/PDF exports accept locationId and enforce staff location scope")
    void domainExports_acceptLocationIdAndEnforceStaffScope() throws Exception {
        staffReportPermissionRepository.save(StaffReportPermission.builder()
                .tenantId(tenantId).userId(staffUser.getId())
                .canViewSales(true).canViewCollections(true).canExport(true).build());

        // Staff restricted to locB cannot export locA inventory -> 403
        mockMvc.perform(get("/api/v1/reports/exports/inventory/excel")
                        .header("Authorization", staffToken)
                        .header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locA.getId())))
                .andExpect(status().isForbidden());

        String[] exportUrls = {
                "/api/v1/reports/exports/sales/excel",
                "/api/v1/reports/exports/sales/pdf",
                "/api/v1/reports/exports/inventory/excel",
                "/api/v1/reports/exports/inventory/pdf",
                "/api/v1/reports/exports/register-eod/excel",
                "/api/v1/reports/exports/register-eod/pdf"
        };

        for (String url : exportUrls) {
            MvcResult res = mockMvc.perform(get(url)
                            .header("Authorization", ownerToken)
                            .header("X-Tenant-ID", tenantId)
                            .param("locationId", String.valueOf(locB.getId())))
                    .andExpect(status().isOk())
                    .andReturn();
            assertThat(res.getResponse().getContentAsByteArray()).isNotEmpty();
        }
    }

    @Test
    @DisplayName("Operational alerts low-stock check is scoped by locationId when provided")
    void operationalAlerts_lowStockScopedByLocationId() throws Exception {
        // locB has quantity=2 (<= lowStockThreshold=5) -> CRITICAL_LOW_STOCK alert
        mockMvc.perform(get("/api/v1/reports/alerts")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locB.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value("CRITICAL_LOW_STOCK"));

        // locA has quantity=15 (> lowStockThreshold=5) -> ALL_METRICS_NOMINAL
        mockMvc.perform(get("/api/v1/reports/alerts")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locA.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value("ALL_METRICS_NOMINAL"));
    }
}
