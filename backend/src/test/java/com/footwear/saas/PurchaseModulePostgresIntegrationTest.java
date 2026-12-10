package com.footwear.saas;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.catalog.entity.*;
import com.footwear.saas.modules.catalog.repository.*;
import com.footwear.saas.modules.inventory.entity.Inventory;
import com.footwear.saas.modules.inventory.entity.StockMovement;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.inventory.repository.StockMovementRepository;
import com.footwear.saas.modules.locations.dto.LocationDtos.CreateLocationRequest;
import com.footwear.saas.modules.locations.dto.LocationDtos.LocationDto;
import com.footwear.saas.modules.locations.dto.LocationDtos.StaffLocationPermissionDto;
import com.footwear.saas.modules.locations.service.LocationService;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.*;
import com.footwear.saas.modules.reports.dto.SalesOverviewDto;
import com.footwear.saas.modules.reports.service.ReportsAnalyticsService;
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
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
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
public class PurchaseModulePostgresIntegrationTest {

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
    @Autowired private InventoryRepository inventoryRepository;
    @Autowired private StockMovementRepository stockMovementRepository;
    @Autowired private ReportsAnalyticsService reportsAnalyticsService;

    private String tenantId;
    private String ownerToken;
    private String staffToken;
    private LocationDto locA;
    private LocationDto locB;
    private ProductVariant variant;
    private String sfx;

    @BeforeEach
    void setup() {
        sfx = UUID.randomUUID().toString().substring(0, 6);
        tenantId = "pur_" + sfx;
        TenantContext.setTenantId(tenantId);

        tenantRepository.save(Tenant.builder()
                .id(tenantId).name("Purchase Shop " + sfx).subdomain("pur-" + sfx).status("ACTIVE").currency("INR").build());

        Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").build()));
        Role staffRole = roleRepository.findByName("ROLE_STAFF")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_STAFF").build()));

        User ownerUser = userRepository.save(User.builder()
                .tenantId(tenantId).username("owpur_" + sfx).email("owpur_" + sfx + "@shop.com")
                .firstName("Owner").lastName("Pur").passwordHash("pw").isActive(true).roles(Set.of(ownerRole)).build());
        User staffUser = userRepository.save(User.builder()
                .tenantId(tenantId).username("stpur_" + sfx).email("stpur_" + sfx + "@shop.com")
                .firstName("Staff").lastName("Pur").passwordHash("pw").isActive(true).roles(Set.of(staffRole)).build());

        ownerToken = "Bearer " + tokenProvider.generateAccessToken(ownerUser);
        staffToken = "Bearer " + tokenProvider.generateAccessToken(staffUser);

        locA = locationService.createLocation(tenantId, CreateLocationRequest.builder()
                .code("WH1").name("Central Warehouse").locationType("WAREHOUSE").build());
        locB = locationService.createLocation(tenantId, CreateLocationRequest.builder()
                .code("ST1").name("Retail Store").locationType("STORE").build());

        locationService.saveStaffLocationPermission(tenantId, StaffLocationPermissionDto.builder()
                .userId(staffUser.getId())
                .locationId(locB.getId())
                .build());

        Brand brand = brandRepository.save(Brand.builder().tenantId(tenantId).name("Campus_" + sfx).code("CM" + sfx).isActive(true).build());
        Category cat = categoryRepository.save(Category.builder().tenantId(tenantId).name("Casual_" + sfx).code("CS" + sfx).isActive(true).build());
        FootwearSizeSystem ss = sizeSystemRepository.findAll().stream().findFirst()
                .orElseGet(() -> sizeSystemRepository.save(FootwearSizeSystem.builder().code("UK_" + sfx).name("UK").region("UK").build()));
        Product prod = productRepository.save(Product.builder()
                .tenantId(tenantId).name("Runner " + sfx).articleNumber("ARTPUR-" + sfx).brand(brand).category(cat).gender("UNISEX").status("ACTIVE").build());
        variant = variantRepository.save(ProductVariant.builder()
                .tenantId(tenantId).product(prod).sizeSystem(ss).sizeValue("8").color("Blue")
                .sku("SKUPUR-" + sfx).barcode("BCPUR-" + sfx)
                .sellingPrice(new BigDecimal("1999.00")).mrp(new BigDecimal("2499.00")).status("ACTIVE").build());
    }

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("Supplier -> PO -> Partial & Full GRN updates inventory, records PURCHASE_GRN movement, rejects over-receipt, and keeps sales zero")
    void purchaseLifecycle_updatesInventoryWithoutInflatingSales() throws Exception {
        // 1. Create Supplier
        SaveSupplierRequest supReq = SaveSupplierRequest.builder()
                .code("SUP-" + sfx)
                .name("Metro Footwear Distributors")
                .phone("9876543210")
                .gstin("27AABCM1234F1Z5")
                .build();
        MvcResult supRes = mockMvc.perform(post("/api/v1/purchases/suppliers")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(supReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.code").value("SUP-" + sfx.toUpperCase()))
                .andReturn();
        Long supplierId = objectMapper.readTree(supRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        // 2. Create PO (DRAFT) for 10 units at locA, then submit -> ORDERED
        CreatePurchaseOrderRequest poReq = CreatePurchaseOrderRequest.builder()
                .supplierId(supplierId)
                .locationId(locA.getId())
                .status("DRAFT")
                .items(List.of(CreatePurchaseOrderItemRequest.builder()
                        .variantId(variant.getId())
                        .orderedQty(10)
                        .unitCost(new BigDecimal("900.00"))
                        .gstRate(new BigDecimal("12.00"))
                        .build()))
                .build();
        MvcResult poRes = mockMvc.perform(post("/api/v1/purchases/orders")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(poReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andReturn();
        Long poId = objectMapper.readTree(poRes.getResponse().getContentAsString()).path("data").path("id").asLong();
        Long poItemId = objectMapper.readTree(poRes.getResponse().getContentAsString()).path("data").path("items").get(0).path("id").asLong();

        mockMvc.perform(post("/api/v1/purchases/orders/" + poId + "/submit")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ORDERED"));

        // 3. Partial GRN (6 units) -> PO becomes PARTIALLY_RECEIVED, inventory(locA) == 6
        ReceiveGrnRequest grn1 = ReceiveGrnRequest.builder()
                .purchaseOrderId(poId)
                .supplierInvoiceNumber("INV-101")
                .items(List.of(ReceiveGrnItemRequest.builder()
                        .poItemId(poItemId)
                        .variantId(variant.getId())
                        .receivedQty(6)
                        .build()))
                .build();
        mockMvc.perform(post("/api/v1/purchases/grns")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(grn1)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/purchases/orders")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locA.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].status").value("PARTIALLY_RECEIVED"));

        Inventory invA = inventoryRepository.findByTenantIdAndLocationIdAndVariantId(tenantId, locA.getId(), variant.getId()).orElseThrow();
        assertThat(invA.getQuantity()).isEqualTo(6);

        // 4. Over-receipt (5 > remaining 4) -> rejected (4xx/409/400)
        ReceiveGrnRequest overGrn = ReceiveGrnRequest.builder()
                .purchaseOrderId(poId)
                .items(List.of(ReceiveGrnItemRequest.builder()
                        .poItemId(poItemId)
                        .variantId(variant.getId())
                        .receivedQty(5)
                        .build()))
                .build();
        mockMvc.perform(post("/api/v1/purchases/grns")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(overGrn)))
                .andExpect(status().is4xxClientError());

        // 5. Final GRN (4 units) -> PO becomes RECEIVED, inventory(locA) == 10, PURCHASE_GRN movements recorded
        ReceiveGrnRequest grn2 = ReceiveGrnRequest.builder()
                .purchaseOrderId(poId)
                .items(List.of(ReceiveGrnItemRequest.builder()
                        .poItemId(poItemId)
                        .variantId(variant.getId())
                        .receivedQty(4)
                        .build()))
                .build();
        mockMvc.perform(post("/api/v1/purchases/grns")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(grn2)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/purchases/orders")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locA.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].status").value("RECEIVED"));

        Inventory finalInvA = inventoryRepository.findByTenantIdAndLocationIdAndVariantId(tenantId, locA.getId(), variant.getId()).orElseThrow();
        assertThat(finalInvA.getQuantity()).isEqualTo(10);

        List<StockMovement> movements = stockMovementRepository.findAllByTenantIdWithDetails(tenantId, PageRequest.of(0, 10)).getContent();
        assertThat(movements).hasSize(2);
        assertThat(movements).allMatch(m -> "PURCHASE_GRN".equals(m.getMovementType()));

        // 6. Verify Sales Overview remains ZERO (no sales/GST revenue inflation)
        SalesOverviewDto salesOverview = reportsAnalyticsService.generateSalesOverview(
                tenantId, Instant.now().minus(1, ChronoUnit.DAYS), Instant.now().plus(1, ChronoUnit.HOURS));
        assertThat(salesOverview.getGrossBillingAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(salesOverview.getOutputTaxTotal()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(salesOverview.getTotalInvoices()).isZero();
    }

    @Test
    @DisplayName("StaffLocationPermission enforces 403 on unassigned locationId in Purchase Orders & GRNs")
    void staffLocationPermission_enforcedInPurchaseOrdersAndGrns() throws Exception {
        SaveSupplierRequest supReq = SaveSupplierRequest.builder()
                .code("SUP-RBAC-" + sfx)
                .name("RBAC Supplier")
                .build();
        MvcResult supRes = mockMvc.perform(post("/api/v1/purchases/suppliers")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(supReq)))
                .andExpect(status().isCreated())
                .andReturn();
        Long supplierId = objectMapper.readTree(supRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Staff restricted to locB cannot create PO for locA -> 403
        CreatePurchaseOrderRequest poLocA = CreatePurchaseOrderRequest.builder()
                .supplierId(supplierId)
                .locationId(locA.getId())
                .items(List.of(CreatePurchaseOrderItemRequest.builder().variantId(variant.getId()).orderedQty(3).build()))
                .build();
        mockMvc.perform(post("/api/v1/purchases/orders")
                        .header("Authorization", staffToken)
                        .header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(poLocA)))
                .andExpect(status().isForbidden());

        // Staff restricted to locB cannot receive direct GRN for locA -> 403
        ReceiveGrnRequest grnLocA = ReceiveGrnRequest.builder()
                .supplierId(supplierId)
                .locationId(locA.getId())
                .items(List.of(ReceiveGrnItemRequest.builder().variantId(variant.getId()).receivedQty(2).build()))
                .build();
        mockMvc.perform(post("/api/v1/purchases/grns")
                        .header("Authorization", staffToken)
                        .header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(grnLocA)))
                .andExpect(status().isForbidden());
    }
}
