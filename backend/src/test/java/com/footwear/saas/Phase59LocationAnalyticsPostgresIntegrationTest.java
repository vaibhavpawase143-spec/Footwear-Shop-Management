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
import com.footwear.saas.modules.locations.entity.StaffLocationPermission;
import com.footwear.saas.modules.locations.repository.StaffLocationPermissionRepository;
import com.footwear.saas.modules.locations.service.LocationService;
import com.footwear.saas.modules.pos.entity.Sale;
import com.footwear.saas.modules.pos.entity.SaleItem;
import com.footwear.saas.modules.pos.entity.SalePayment;
import com.footwear.saas.modules.pos.repository.SaleItemRepository;
import com.footwear.saas.modules.pos.repository.SalePaymentRepository;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.reports.dto.CustomReportQueryDto;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class Phase59LocationAnalyticsPostgresIntegrationTest {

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
    @Autowired private SaleRepository saleRepository;
    @Autowired private SaleItemRepository saleItemRepository;
    @Autowired private SalePaymentRepository salePaymentRepository;
    @Autowired private StaffReportPermissionRepository staffReportPermissionRepository;
    @Autowired private StaffLocationPermissionRepository staffLocationPermissionRepository;

    private String tenantId;
    private String ownerToken;
    private String staffToken;
    private User owner;
    private User staffUser;
    private LocationDto storeA;
    private LocationDto storeB;

    @BeforeEach
    void setup() {
        String sfx = UUID.randomUUID().toString().substring(0, 6);
        tenantId = "p59_" + sfx;
        TenantContext.setTenantId(tenantId);

        tenantRepository.save(Tenant.builder()
                .id(tenantId).name("Phase59 Shop " + sfx).subdomain("p59-" + sfx).status("ACTIVE").currency("INR").build());

        Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").build()));
        Role staffRole = roleRepository.findByName("ROLE_STAFF")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_STAFF").build()));

        owner = userRepository.save(User.builder()
                .tenantId(tenantId).username("ow59_" + sfx).email("ow59_" + sfx + "@shop.com")
                .firstName("Owner").lastName("59").passwordHash("pw").isActive(true).roles(Set.of(ownerRole)).build());
        staffUser = userRepository.save(User.builder()
                .tenantId(tenantId).username("st59_" + sfx).email("st59_" + sfx + "@shop.com")
                .firstName("Staff").lastName("59").passwordHash("pw").isActive(true).roles(Set.of(staffRole)).build());

        ownerToken = "Bearer " + tokenProvider.generateAccessToken(owner);
        staffToken = "Bearer " + tokenProvider.generateAccessToken(staffUser);

        storeA = locationService.createLocation(tenantId, CreateLocationRequest.builder()
                .code("STA").name("Store Alpha").locationType("STORE").build());
        storeB = locationService.createLocation(tenantId, CreateLocationRequest.builder()
                .code("STB").name("Store Beta").locationType("STORE").build());

        Brand brand = brandRepository.save(Brand.builder().tenantId(tenantId).name("Puma_" + sfx).code("PM" + sfx).isActive(true).build());
        Category cat = categoryRepository.save(Category.builder().tenantId(tenantId).name("Sneakers_" + sfx).code("SN" + sfx).isActive(true).build());
        FootwearSizeSystem ss = sizeSystemRepository.findAll().stream().findFirst()
                .orElseGet(() -> sizeSystemRepository.save(FootwearSizeSystem.builder().code("UK_" + sfx).name("UK").region("UK").build()));
        Product prod = productRepository.save(Product.builder()
                .tenantId(tenantId).name("RS-X " + sfx).articleNumber("ART59-" + sfx).brand(brand).category(cat).gender("UNISEX").status("ACTIVE").build());
        ProductVariant variant = variantRepository.save(ProductVariant.builder()
                .tenantId(tenantId).product(prod).sizeSystem(ss).sizeValue("8").color("White")
                .sku("SKU59-" + sfx).sellingPrice(new BigDecimal("2500.00")).mrp(new BigDecimal("3000.00")).status("ACTIVE").build());

        inventoryService.setOpeningStock(OpeningStockRequest.builder().locationId(storeA.getId()).variantId(variant.getId()).quantity(10).build(), "owner");
        inventoryService.setOpeningStock(OpeningStockRequest.builder().locationId(storeB.getId()).variantId(variant.getId()).quantity(4).build(), "owner");

        // Sale at Store Alpha (2500 CASH)
        Sale sA = saleRepository.save(Sale.builder()
                .tenantId(tenantId).locationId(storeA.getId()).saleNumber("INV59-A-" + sfx)
                .publicAccessToken(UUID.randomUUID().toString()).salesperson(owner).salespersonName("Owner")
                .subtotal(new BigDecimal("2500.00")).grandTotal(new BigDecimal("2500.00"))
                .paidAmount(new BigDecimal("2500.00")).paymentStatus("PAID").build());
        saleItemRepository.save(SaleItem.builder()
                .tenantId(tenantId).sale(sA).variant(variant).productName(prod.getName())
                .articleNumber(prod.getArticleNumber()).brandName(brand.getName()).sku(variant.getSku()).sizeSystem("UK").sizeValue("8").color("White")
                .quantity(1).unitPrice(new BigDecimal("2500.00")).mrp(new BigDecimal("3000.00"))
                .itemTotal(new BigDecimal("2500.00")).build());
        salePaymentRepository.save(SalePayment.builder()
                .tenantId(tenantId).sale(sA).paymentMethod("CASH").amount(new BigDecimal("2500.00")).build());

        // Sale at Store Beta (5000 UPI)
        Sale sB = saleRepository.save(Sale.builder()
                .tenantId(tenantId).locationId(storeB.getId()).saleNumber("INV59-B-" + sfx)
                .publicAccessToken(UUID.randomUUID().toString()).salesperson(owner).salespersonName("Owner")
                .subtotal(new BigDecimal("5000.00")).grandTotal(new BigDecimal("5000.00"))
                .paidAmount(new BigDecimal("5000.00")).paymentStatus("PAID").build());
        saleItemRepository.save(SaleItem.builder()
                .tenantId(tenantId).sale(sB).variant(variant).productName(prod.getName())
                .articleNumber(prod.getArticleNumber()).brandName(brand.getName()).sku(variant.getSku()).sizeSystem("UK").sizeValue("8").color("White")
                .quantity(2).unitPrice(new BigDecimal("2500.00")).mrp(new BigDecimal("3000.00"))
                .itemTotal(new BigDecimal("5000.00")).build());
        salePaymentRepository.save(SalePayment.builder()
                .tenantId(tenantId).sale(sB).paymentMethod("UPI").amount(new BigDecimal("5000.00")).build());
    }

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("Location-scoped SalesOverview, RegisterEod, InventorySummary & StaffLocationPermission isolation")
    void locationScopedReports_andStaffLocationIsolation() throws Exception {
        mockMvc.perform(get("/api/v1/reports/sales/overview")
                        .param("locationId", storeA.getId().toString())
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalInvoices").value(1))
                .andExpect(jsonPath("$.data.netBillingValue").value(2500.00));

        mockMvc.perform(get("/api/v1/reports/payments/register-eod")
                        .param("locationId", storeB.getId().toString())
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalPosCollections").value(5000.00))
                .andExpect(jsonPath("$.data.netRecordedCashMovement").value(0));

        mockMvc.perform(get("/api/v1/reports/inventory/summary")
                        .param("locationId", storeB.getId().toString())
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalPhysicalUnits").value(4));

        // Staff restricted to Store A cannot query Store B
        staffReportPermissionRepository.save(StaffReportPermission.builder()
                .tenantId(tenantId).userId(staffUser.getId()).canViewSales(true).canViewCollections(true).build());
        staffLocationPermissionRepository.save(StaffLocationPermission.builder()
                .tenantId(tenantId).userId(staffUser.getId()).locationId(storeA.getId()).build());

        mockMvc.perform(get("/api/v1/reports/sales/overview")
                        .param("locationId", storeB.getId().toString())
                        .header("Authorization", staffToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/reports/sales/overview")
                        .header("Authorization", staffToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.netBillingValue").value(2500.00));
    }

    @Test
    @DisplayName("CustomReportDimension.LOCATION preview, export, and incompatible pair rejection")
    void customReportDimensionLocation_previewExportAndValidation() throws Exception {
        CustomReportQueryDto query = CustomReportQueryDto.builder()
                .dimensions(List.of("LOCATION"))
                .metrics(List.of("INVOICE_COUNT", "NET_BILLING", "UNITS_SOLD"))
                .dateRange("THIS_MONTH")
                .build();

        mockMvc.perform(post("/api/v1/reports/custom/run")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(query)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rows.length()").value(2));

        CustomReportQueryDto invalidPair = CustomReportQueryDto.builder()
                .dimensions(List.of("LOCATION", "PAYMENT_MODE"))
                .metrics(List.of("COLLECTIONS"))
                .dateRange("THIS_MONTH")
                .build();

        mockMvc.perform(post("/api/v1/reports/custom/run")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidPair)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("LocationConsolidation and SalesComparison Excel/PDF exports return valid uncached binaries")
    void locationConsolidationAndSalesComparisonExports_returnValidBinaries() throws Exception {
        MvcResult locXlsx = mockMvc.perform(get("/api/v1/reports/export/locations-consolidation/excel")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-cache, no-store, must-revalidate"))
                .andReturn();
        assertThat(new String(locXlsx.getResponse().getContentAsByteArray(), 0, 2, StandardCharsets.US_ASCII)).isEqualTo("PK");

        MvcResult locPdf = mockMvc.perform(get("/api/v1/reports/export/locations-consolidation/pdf")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(new String(locPdf.getResponse().getContentAsByteArray(), 0, 4, StandardCharsets.US_ASCII)).isEqualTo("%PDF");

        MvcResult cmpXlsx = mockMvc.perform(get("/api/v1/reports/export/sales-comparison/excel")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(new String(cmpXlsx.getResponse().getContentAsByteArray(), 0, 2, StandardCharsets.US_ASCII)).isEqualTo("PK");

        MvcResult cmpPdf = mockMvc.perform(get("/api/v1/reports/export/sales-comparison/pdf")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(new String(cmpPdf.getResponse().getContentAsByteArray(), 0, 4, StandardCharsets.US_ASCII)).isEqualTo("%PDF");
    }
}
