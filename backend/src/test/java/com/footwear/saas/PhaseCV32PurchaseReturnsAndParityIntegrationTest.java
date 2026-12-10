package com.footwear.saas;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.catalog.entity.Brand;
import com.footwear.saas.modules.catalog.entity.Category;
import com.footwear.saas.modules.catalog.entity.FootwearSizeSystem;
import com.footwear.saas.modules.catalog.entity.Product;
import com.footwear.saas.modules.catalog.entity.ProductVariant;
import com.footwear.saas.modules.catalog.repository.BrandRepository;
import com.footwear.saas.modules.catalog.repository.CategoryRepository;
import com.footwear.saas.modules.catalog.repository.FootwearSizeSystemRepository;
import com.footwear.saas.modules.catalog.repository.ProductRepository;
import com.footwear.saas.modules.catalog.repository.ProductVariantRepository;
import com.footwear.saas.modules.inventory.entity.Inventory;
import com.footwear.saas.modules.inventory.entity.StockMovement;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.inventory.repository.StockMovementRepository;
import com.footwear.saas.modules.locations.dto.LocationDtos.CreateLocationRequest;
import com.footwear.saas.modules.locations.dto.LocationDtos.LocationDto;
import com.footwear.saas.modules.locations.dto.LocationDtos.StaffLocationPermissionDto;
import com.footwear.saas.modules.locations.service.LocationService;
import com.footwear.saas.modules.pos.dto.CartItemRequest;
import com.footwear.saas.modules.pos.dto.CheckoutRequest;
import com.footwear.saas.modules.pos.dto.PaymentRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.CreatePurchaseReturnItemRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.CreatePurchaseReturnRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.ReceiveGrnItemRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.ReceiveGrnRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.SaveSupplierRequest;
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
public class PhaseCV32PurchaseReturnsAndParityIntegrationTest {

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
        tenantId = "pc32_" + sfx;
        TenantContext.setTenantId(tenantId);

        tenantRepository.save(Tenant.builder()
                .id(tenantId).name("PhaseC Shop " + sfx).subdomain("pc32-" + sfx).status("ACTIVE").currency("INR").build());

        Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").build()));
        Role staffRole = roleRepository.findByName("ROLE_STAFF")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_STAFF").build()));

        User ownerUser = userRepository.save(User.builder()
                .tenantId(tenantId).username("owpc_" + sfx).email("owpc_" + sfx + "@shop.com")
                .firstName("Owner").lastName("PC").passwordHash("pw").isActive(true).roles(Set.of(ownerRole)).build());
        staffUser = userRepository.save(User.builder()
                .tenantId(tenantId).username("stpc_" + sfx).email("stpc_" + sfx + "@shop.com")
                .firstName("Staff").lastName("PC").passwordHash("pw").isActive(true).roles(Set.of(staffRole)).build());

        ownerToken = "Bearer " + tokenProvider.generateAccessToken(ownerUser);
        staffToken = "Bearer " + tokenProvider.generateAccessToken(staffUser);

        locA = locationService.createLocation(tenantId, CreateLocationRequest.builder()
                .code("LA").name("Main Store").locationType("STORE").build());
        locB = locationService.createLocation(tenantId, CreateLocationRequest.builder()
                .code("LB").name("Branch B").locationType("STORE").build());

        locationService.saveStaffLocationPermission(tenantId, StaffLocationPermissionDto.builder()
                .userId(staffUser.getId()).locationId(locB.getId()).build());

        Brand brand = brandRepository.save(Brand.builder().tenantId(tenantId).name("Adidas_" + sfx).code("AD" + sfx).isActive(true).build());
        Category cat = categoryRepository.save(Category.builder().tenantId(tenantId).name("Running_" + sfx).code("RN" + sfx).isActive(true).build());
        FootwearSizeSystem ss = sizeSystemRepository.findAll().stream().findFirst()
                .orElseGet(() -> sizeSystemRepository.save(FootwearSizeSystem.builder().code("UK_" + sfx).name("UK").region("UK").build()));
        Product prod = productRepository.save(Product.builder()
                .tenantId(tenantId).name("Ultraboost " + sfx).articleNumber("ARTPC-" + sfx).brand(brand).category(cat).gender("UNISEX").status("ACTIVE").build());
        variant = variantRepository.save(ProductVariant.builder()
                .tenantId(tenantId).product(prod).sizeSystem(ss).sizeValue("9").color("Blue")
                .sku("SKUPC-" + sfx).barcode("BCPC-" + sfx)
                .sellingPrice(new BigDecimal("1500.00")).mrp(new BigDecimal("1800.00")).status("ACTIVE").build());
    }

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("Purchase Return decrements location stock (PURCHASE_RETURN), reduces supplier payable, rejects over-return, and enforces StaffLocationPermission")
    void purchaseReturn_fullLifecycle_and_rbac() throws Exception {
        // 1. Create Supplier
        SaveSupplierRequest supReq = SaveSupplierRequest.builder()
                .code("SUPC-" + sfx).name("Vendor C").build();
        MvcResult supRes = mockMvc.perform(post("/api/v1/purchases/suppliers")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(supReq)))
                .andExpect(status().isCreated()).andReturn();
        Long supplierId = objectMapper.readTree(supRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        // 2. Receive GRN of 6 units @ 500.00 at locA -> payable = 3000.00
        ReceiveGrnRequest grnReq = ReceiveGrnRequest.builder()
                .supplierId(supplierId).locationId(locA.getId())
                .items(List.of(ReceiveGrnItemRequest.builder()
                        .variantId(variant.getId()).receivedQty(6).unitCost(new BigDecimal("500.00")).build()))
                .build();
        mockMvc.perform(post("/api/v1/purchases/grns")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(grnReq)))
                .andExpect(status().isCreated());

        // 3. Reject Purchase Return exceeding available stock (10 > 6)
        CreatePurchaseReturnRequest badRet = CreatePurchaseReturnRequest.builder()
                .supplierId(supplierId).locationId(locA.getId())
                .reason("Too many")
                .items(List.of(CreatePurchaseReturnItemRequest.builder()
                        .variantId(variant.getId()).returnQty(10).unitCost(new BigDecimal("500.00")).build()))
                .build();
        mockMvc.perform(post("/api/v1/purchases/returns")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badRet)))
                .andExpect(status().is4xxClientError());

        // 4. Staff restricted to locB cannot create or list returns for locA
        CreatePurchaseReturnRequest validRet = CreatePurchaseReturnRequest.builder()
                .supplierId(supplierId).locationId(locA.getId())
                .reason("Damaged sole")
                .items(List.of(CreatePurchaseReturnItemRequest.builder()
                        .variantId(variant.getId()).returnQty(2).unitCost(new BigDecimal("500.00")).build()))
                .build();
        mockMvc.perform(post("/api/v1/purchases/returns")
                        .header("Authorization", staffToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRet)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/purchases/returns")
                        .header("Authorization", staffToken).header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locA.getId())))
                .andExpect(status().isForbidden());

        // 5. Owner creates Purchase Return of 2 units @ 500.00 = 1000.00 -> stock 4, payable 2000.00
        mockMvc.perform(post("/api/v1/purchases/returns")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRet)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.totalAmount").value(1000.0));

        Inventory invA = inventoryRepository
                .findByTenantIdAndLocationIdAndVariantId(tenantId, locA.getId(), variant.getId())
                .orElseThrow();
        assertThat(invA.getQuantity()).isEqualTo(4);

        List<StockMovement> movements = stockMovementRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        assertThat(movements).anyMatch(m -> "PURCHASE_RETURN".equals(m.getMovementType()) && m.getBalanceBefore() == 6 && m.getBalanceAfter() == 4);

        mockMvc.perform(get("/api/v1/purchases/suppliers")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].currentPayableBalance").value(2000.0));

        mockMvc.perform(get("/api/v1/purchases/suppliers/" + supplierId + "/ledger")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].entryType").value("PURCHASE_RETURN"));
    }

    @Test
    @DisplayName("Remaining analytics endpoints support locationId filtering and StaffLocationPermission RBAC")
    void analyticsLocationParity_filtersAndEnforcesRbac() throws Exception {
        // Seed stock at locA and locB, then checkout 1 unit at locA only
        SaveSupplierRequest supReq = SaveSupplierRequest.builder().code("SUPP-" + sfx).name("Vendor P").build();
        MvcResult supRes = mockMvc.perform(post("/api/v1/purchases/suppliers")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(supReq)))
                .andExpect(status().isCreated()).andReturn();
        Long supplierId = objectMapper.readTree(supRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        ReceiveGrnRequest grnA = ReceiveGrnRequest.builder()
                .supplierId(supplierId).locationId(locA.getId())
                .items(List.of(ReceiveGrnItemRequest.builder().variantId(variant.getId()).receivedQty(5).unitCost(new BigDecimal("800.00")).build()))
                .build();
        mockMvc.perform(post("/api/v1/purchases/grns")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(grnA)))
                .andExpect(status().isCreated());

        CheckoutRequest checkout = new CheckoutRequest();
        checkout.setLocationId(locA.getId());
        CartItemRequest item = new CartItemRequest();
        item.setVariantId(variant.getId());
        item.setQuantity(1);
        checkout.setItems(List.of(item));
        PaymentRequest pay = new PaymentRequest();
        pay.setPaymentMethod("CASH");
        pay.setAmount(new BigDecimal("1600.00"));
        checkout.setPayments(List.of(pay));
        mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(checkout)))
                .andExpect(status().isCreated());

        // locA has 1 sale; locB has 0 sales
        mockMvc.perform(get("/api/v1/reports/sales/trend")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locA.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].invoiceCount").value(1));

        mockMvc.perform(get("/api/v1/reports/sales/trend")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locB.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));

        mockMvc.perform(get("/api/v1/reports/sales/comparison")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locB.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.invoiceCount.currentValue").value(0));

        mockMvc.perform(get("/api/v1/reports/sales/hourly-rush")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locB.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(14))
                .andExpect(jsonPath("$.data[?(@.invoiceCount > 0)]").isEmpty());

        mockMvc.perform(get("/api/v1/reports/sales/products")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locA.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(1));

        mockMvc.perform(get("/api/v1/reports/catalog/contribution")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locB.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.brands.length()").value(0));

        // Staff restricted to locB gets 403 when querying locA
        staffReportPermissionRepository.save(StaffReportPermission.builder()
                .tenantId(tenantId).userId(staffUser.getId()).canViewSales(true).build());
        mockMvc.perform(get("/api/v1/reports/sales/trend")
                        .header("Authorization", staffToken).header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locA.getId())))
                .andExpect(status().isForbidden());
    }
}
