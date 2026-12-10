package com.footwear.saas;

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
import com.footwear.saas.modules.locations.entity.StaffLocationPermission;
import com.footwear.saas.modules.locations.repository.StaffLocationPermissionRepository;
import com.footwear.saas.modules.locations.service.LocationService;
import com.footwear.saas.modules.locations.service.StockTransferService;
import com.footwear.saas.modules.reports.cache.CacheDomain;
import com.footwear.saas.modules.reports.cache.ReportCacheInvalidationListener;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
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
public class OptionBMultiStorePostgresIntegrationTest {

    @Autowired private MockMvc mockMvc;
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
    @Autowired private StaffLocationPermissionRepository staffLocationPermissionRepository;
    @Autowired private ReportCacheInvalidationListener cacheInvalidationListener;

    private String tenantId;
    private String ownerToken;
    private String staffToken;
    private User staffUser;
    private ProductVariant variant;

    @BeforeEach
    void setup() {
        String sfx = UUID.randomUUID().toString().substring(0, 6);
        tenantId = "optb_" + sfx;
        TenantContext.setTenantId(tenantId);

        tenantRepository.save(Tenant.builder()
                .id(tenantId)
                .name("OptionB MultiStore " + sfx)
                .subdomain("optb-" + sfx)
                .status("ACTIVE")
                .currency("INR")
                .build());

        Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").build()));
        Role staffRole = roleRepository.findByName("ROLE_STAFF")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_STAFF").build()));

        User owner = userRepository.save(User.builder()
                .tenantId(tenantId).username("ow_b_" + sfx).email("ow_b_" + sfx + "@shop.com")
                .firstName("Owner").lastName("B").passwordHash("pw").isActive(true).roles(Set.of(ownerRole)).build());
        staffUser = userRepository.save(User.builder()
                .tenantId(tenantId).username("st_b_" + sfx).email("st_b_" + sfx + "@shop.com")
                .firstName("Staff").lastName("B").passwordHash("pw").isActive(true).roles(Set.of(staffRole)).build());

        ownerToken = "Bearer " + tokenProvider.generateAccessToken(owner);
        staffToken = "Bearer " + tokenProvider.generateAccessToken(staffUser);

        Brand brand = brandRepository.save(Brand.builder().tenantId(tenantId).name("Nike_" + sfx).code("NK" + sfx).isActive(true).build());
        Category cat = categoryRepository.save(Category.builder().tenantId(tenantId).name("Running_" + sfx).code("RN" + sfx).isActive(true).build());
        FootwearSizeSystem ss = sizeSystemRepository.findAll().stream().findFirst()
                .orElseGet(() -> sizeSystemRepository.save(FootwearSizeSystem.builder().code("UK_" + sfx).name("UK").region("UK").build()));
        Product prod = productRepository.save(Product.builder()
                .tenantId(tenantId).name("Pegasus " + sfx).articleNumber("ART-" + sfx).brand(brand).category(cat).gender("UNISEX").status("ACTIVE").build());
        variant = variantRepository.save(ProductVariant.builder()
                .tenantId(tenantId).product(prod).sizeSystem(ss).sizeValue("9").color("Black")
                .sku("SKU-B-" + sfx).sellingPrice(new BigDecimal("4000.00")).mrp(new BigDecimal("4500.00")).status("ACTIVE").build());
    }

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("V29 Stock Conservation: PENDING -> IN_TRANSIT -> RECEIVED and IN_TRANSIT -> CANCELLED with zero revenue inflation")
    void stockTransfer_conservesStockAcrossAllStatesAndNeverInflatesRevenue() throws Exception {
        LocationDto warehouse = locationService.createLocation(tenantId, CreateLocationRequest.builder()
                .code("WH01").name("Central Godown").locationType("WAREHOUSE").city("Pune").build());
        LocationDto branch = locationService.createLocation(tenantId, CreateLocationRequest.builder()
                .code("BR02").name("Branch Two").locationType("STORE").city("Pune").build());

        // Location-aware OPENING_STOCK at both warehouse and branch
        inventoryService.setOpeningStock(OpeningStockRequest.builder()
                .locationId(warehouse.getId()).variantId(variant.getId()).quantity(20).build(), "owner");
        inventoryService.setOpeningStock(OpeningStockRequest.builder()
                .locationId(branch.getId()).variantId(variant.getId()).quantity(5).build(), "owner");

        // Create transfer: 7 units WH01 -> BR02
        StockTransferDto trf = stockTransferService.createTransfer(tenantId, "owner", CreateStockTransferRequest.builder()
                .sourceLocationId(warehouse.getId())
                .destinationLocationId(branch.getId())
                .items(List.of(CreateStockTransferItemRequest.builder().variantId(variant.getId()).quantity(7).build()))
                .build());
        assertThat(trf.getStatus()).isEqualTo("PENDING");

        // Dispatch -> IN_TRANSIT: 13 + 5 = 18 on-hand, 7 in-transit => 25 conserved, 0 netBilling
        StockTransferDto dispatched = stockTransferService.dispatchTransfer(tenantId, trf.getId(), "owner");
        assertThat(dispatched.getStatus()).isEqualTo("IN_TRANSIT");

        mockMvc.perform(get("/api/v1/reports/locations/consolidation")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalLocationStockUnits").value(18))
                .andExpect(jsonPath("$.data.totalInTransitUnits").value(7))
                .andExpect(jsonPath("$.data.totalConservedTenantStockUnits").value(25))
                .andExpect(jsonPath("$.data.totalNetBilling").value(0));

        // Receive -> RECEIVED: 13 + 12 = 25 on-hand, 0 in-transit => 25 conserved
        StockTransferDto received = stockTransferService.receiveTransfer(tenantId, trf.getId(), "owner");
        assertThat(received.getStatus()).isEqualTo("RECEIVED");
        // Simulate AFTER_COMMIT within @Transactional test rollback boundary
        cacheInvalidationListener.invalidateNow(tenantId, java.util.EnumSet.of(CacheDomain.INVENTORY, CacheDomain.TRANSFERS, CacheDomain.SCORE));

        mockMvc.perform(get("/api/v1/reports/locations/consolidation")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalLocationStockUnits").value(25))
                .andExpect(jsonPath("$.data.totalInTransitUnits").value(0))
                .andExpect(jsonPath("$.data.totalConservedTenantStockUnits").value(25));

        // Second transfer: dispatch 3 units, then cancel -> stock restored to WH01
        StockTransferDto trf2 = stockTransferService.createTransfer(tenantId, "owner", CreateStockTransferRequest.builder()
                .sourceLocationId(warehouse.getId())
                .destinationLocationId(branch.getId())
                .items(List.of(CreateStockTransferItemRequest.builder().variantId(variant.getId()).quantity(3).build()))
                .build());
        stockTransferService.dispatchTransfer(tenantId, trf2.getId(), "owner");
        StockTransferDto cancelled = stockTransferService.cancelTransfer(tenantId, trf2.getId(), "owner");
        assertThat(cancelled.getStatus()).isEqualTo("CANCELLED");
        cacheInvalidationListener.invalidateNow(tenantId, java.util.EnumSet.of(CacheDomain.INVENTORY, CacheDomain.TRANSFERS, CacheDomain.SCORE));

        mockMvc.perform(get("/api/v1/reports/locations/consolidation")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalLocationStockUnits").value(25))
                .andExpect(jsonPath("$.data.totalInTransitUnits").value(0));
    }

    @Test
    @DisplayName("Staff location permission restricts staff consolidation view to assigned location only")
    void staffLocationPermission_isolatesConsolidationToAssignedLocation() throws Exception {
        LocationDto warehouse = locationService.createLocation(tenantId, CreateLocationRequest.builder()
                .code("WH02").name("Godown 2").locationType("WAREHOUSE").build());
        LocationDto branch = locationService.createLocation(tenantId, CreateLocationRequest.builder()
                .code("BR03").name("Branch 3").locationType("STORE").build());

        staffReportPermissionRepository.save(StaffReportPermission.builder()
                .tenantId(tenantId).userId(staffUser.getId()).canViewSales(true).build());
        staffLocationPermissionRepository.save(StaffLocationPermission.builder()
                .tenantId(tenantId).userId(staffUser.getId()).locationId(branch.getId()).build());

        // Requesting restricted warehouse -> 403
        mockMvc.perform(get("/api/v1/reports/locations/consolidation")
                        .param("locationId", warehouse.getId().toString())
                        .header("Authorization", staffToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isForbidden());

        // Requesting default/assigned branch -> 200 scoped to BR03 only
        mockMvc.perform(get("/api/v1/reports/locations/consolidation")
                        .header("Authorization", staffToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.locations.length()").value(1))
                .andExpect(jsonPath("$.data.locations[0].code").value("BR03"));
    }
}
