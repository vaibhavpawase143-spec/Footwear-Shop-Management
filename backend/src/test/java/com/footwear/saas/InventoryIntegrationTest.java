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
import com.footwear.saas.modules.catalog.repository.*;
import com.footwear.saas.modules.inventory.dto.*;
import com.footwear.saas.modules.inventory.entity.Inventory;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.inventory.repository.StockAdjustmentItemRepository;
import com.footwear.saas.modules.inventory.repository.StockAdjustmentRepository;
import com.footwear.saas.modules.inventory.repository.StockMovementRepository;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.entity.TenantSettings;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.modules.tenant.repository.TenantSettingsRepository;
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
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InventoryIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private TenantSettingsRepository tenantSettingsRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private BrandRepository brandRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ProductVariantRepository variantRepository;

    @Autowired
    private FootwearSizeSystemRepository sizeSystemRepository;

    @Autowired
    private InventoryRepository inventoryRepository;

    @Autowired
    private StockMovementRepository stockMovementRepository;

    @Autowired
    private StockAdjustmentRepository stockAdjustmentRepository;

    @Autowired
    private StockAdjustmentItemRepository stockAdjustmentItemRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private String shopAOwnerToken;
    private String shopBOwnerToken;
    private ProductVariant variantA;
    private ProductVariant variantB;

    @BeforeEach
    void setUp() {
        stockAdjustmentItemRepository.deleteAll();
        stockAdjustmentRepository.deleteAll();
        stockMovementRepository.deleteAll();
        inventoryRepository.deleteAll();
        variantRepository.deleteAll();
        productRepository.deleteAll();
        categoryRepository.deleteAll();
        brandRepository.deleteAll();
        userRepository.deleteAll();

        // 1. Setup Tenant Shop A
        tenantRepository.findById("shop-a").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("shop-a")
                        .name("Shop A Footwear")
                        .subdomain("shop-a")
                        .status("ACTIVE")
                        .build()));

        tenantSettingsRepository.findById("shop-a").orElseGet(() ->
                tenantSettingsRepository.save(TenantSettings.builder()
                        .tenantId("shop-a")
                        .lowStockAlertThreshold(5)
                        .build()));

        // 2. Setup Tenant Shop B
        tenantRepository.findById("shop-b").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("shop-b")
                        .name("Shop B Footwear")
                        .subdomain("shop-b")
                        .status("ACTIVE")
                        .build()));

        Role shopOwnerRole = roleRepository.findByName("ROLE_SHOP_OWNER").orElseThrow();

        // Shop A Owner
        User ownerA = userRepository.save(User.builder()
                .tenantId("shop-a")
                .username("inv_owner_a")
                .email("inv_owner_a@shop.com")
                .passwordHash(passwordEncoder.encode("Pass123!"))
                .roles(Set.of(shopOwnerRole))
                .isActive(true)
                .build());
        shopAOwnerToken = jwtTokenProvider.generateAccessToken(ownerA);

        // Shop B Owner
        User ownerB = userRepository.save(User.builder()
                .tenantId("shop-b")
                .username("inv_owner_b")
                .email("inv_owner_b@shop.com")
                .passwordHash(passwordEncoder.encode("Pass123!"))
                .roles(Set.of(shopOwnerRole))
                .isActive(true)
                .build());
        shopBOwnerToken = jwtTokenProvider.generateAccessToken(ownerB);

        FootwearSizeSystem euSystem = sizeSystemRepository.findByCodeIgnoreCase("EU").orElseThrow();

        // Brand & Category for Shop A
        Brand brandA = brandRepository.save(Brand.builder()
                .tenantId("shop-a")
                .name("Nike")
                .code("NIKE")
                .build());

        Category catA = categoryRepository.save(Category.builder()
                .tenantId("shop-a")
                .name("Running")
                .code("RUNNING")
                .build());

        Product prodA = productRepository.save(Product.builder()
                .tenantId("shop-a")
                .name("Pegasus 40")
                .articleNumber("NK-PEG-40")
                .brand(brandA)
                .category(catA)
                .build());

        variantA = variantRepository.save(ProductVariant.builder()
                .tenantId("shop-a")
                .product(prodA)
                .sizeSystem(euSystem)
                .sizeValue("42")
                .color("Volt Green")
                .sku("NK-PEG40-VOLT-42")
                .barcode("112233445566")
                .sellingPrice(new BigDecimal("130.00"))
                .mrp(new BigDecimal("150.00"))
                .build());

        // Brand & Variant for Shop B
        Brand brandB = brandRepository.save(Brand.builder()
                .tenantId("shop-b")
                .name("Adidas")
                .code("ADIDAS")
                .build());

        Category catB = categoryRepository.save(Category.builder()
                .tenantId("shop-b")
                .name("Sneakers")
                .code("SNEAKERS")
                .build());

        Product prodB = productRepository.save(Product.builder()
                .tenantId("shop-b")
                .name("Samba OG")
                .articleNumber("ADI-SAMBA-01")
                .brand(brandB)
                .category(catB)
                .build());

        variantB = variantRepository.save(ProductVariant.builder()
                .tenantId("shop-b")
                .product(prodB)
                .sizeSystem(euSystem)
                .sizeValue("41")
                .color("White/Black")
                .sku("ADI-SAMBA-WHT-41")
                .sellingPrice(new BigDecimal("100.00"))
                .mrp(new BigDecimal("110.00"))
                .build());
    }

    @Test
    @DisplayName("Opening Stock establishment and duplicate opening stock rejection")
    void testOpeningStockRecordAndDuplicateRejection() throws Exception {
        OpeningStockRequest request = OpeningStockRequest.builder()
                .variantId(variantA.getId())
                .quantity(20)
                .lowStockThreshold(6)
                .notes("Initial shop launch stock")
                .build();

        // 1. Establish Opening Stock
        mockMvc.perform(post("/api/v1/inventory/opening-stock")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.quantity").value(20))
                .andExpect(jsonPath("$.data.lowStockThreshold").value(6))
                .andExpect(jsonPath("$.data.status").value("IN_STOCK"));

        // Verify StockMovement logged
        assertThat(stockMovementRepository.count()).isEqualTo(1);
        assertThat(stockMovementRepository.findAll().get(0).getMovementType()).isEqualTo("OPENING_STOCK");
        assertThat(stockMovementRepository.findAll().get(0).getBalanceAfter()).isEqualTo(20);

        // 2. Duplicate Opening Stock should be REJECTED (already established)
        mockMvc.perform(post("/api/v1/inventory/opening-stock")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Stock In flow and audit movement recording")
    void testStockInAndMovement() throws Exception {
        // First establish 10 opening stock
        inventoryRepository.save(Inventory.builder()
                .tenantId("shop-a")
                .variant(variantA)
                .quantity(10)
                .build());

        StockInRequest stockInReq = StockInRequest.builder()
                .variantId(variantA.getId())
                .quantity(15)
                .reason("Purchase Order PO-2026-001 delivery")
                .referenceNumber("PO-2026-001")
                .build();

        mockMvc.perform(post("/api/v1/inventory/stock-in")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(stockInReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.quantity").value(25)); // 10 + 15 = 25

        // Verify Movement
        List<StockMovementDto> movements = stockMovementRepository.findAll().stream()
                .map(sm -> StockMovementDto.builder()
                        .movementType(sm.getMovementType())
                        .quantity(sm.getQuantity())
                        .balanceBefore(sm.getBalanceBefore())
                        .balanceAfter(sm.getBalanceAfter())
                        .build())
                .toList();

        assertThat(movements).hasSize(1);
        assertThat(movements.get(0).getMovementType()).isEqualTo("STOCK_IN");
        assertThat(movements.get(0).getBalanceBefore()).isEqualTo(10);
        assertThat(movements.get(0).getBalanceAfter()).isEqualTo(25);
    }

    @Test
    @DisplayName("Stock Out and Negative Stock Prevention")
    void testStockOutAndNegativeStockPrevention() throws Exception {
        // Establish initial stock = 15
        inventoryRepository.save(Inventory.builder()
                .tenantId("shop-a")
                .variant(variantA)
                .quantity(15)
                .build());

        // 1. Valid Stock Out of 5 units -> remaining = 10
        StockOutRequest validReq = StockOutRequest.builder()
                .variantId(variantA.getId())
                .quantity(5)
                .reason("Store floor display transfer")
                .referenceNumber("TR-01")
                .build();

        mockMvc.perform(post("/api/v1/inventory/stock-out")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.quantity").value(10));

        // 2. Excessive Stock Out of 15 units (only 10 available) -> MUST FAIL
        StockOutRequest excessiveReq = StockOutRequest.builder()
                .variantId(variantA.getId())
                .quantity(15)
                .reason("Excessive transfer")
                .build();

        mockMvc.perform(post("/api/v1/inventory/stock-out")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(excessiveReq)))
                .andExpect(status().isBadRequest());

        // Ensure database balance remains 10 (never negative)
        Inventory currentInv = inventoryRepository.findByTenantIdAndVariantId("shop-a", variantA.getId()).orElseThrow();
        assertThat(currentInv.getQuantity()).isEqualTo(10);
    }

    @Test
    @DisplayName("Stock Adjustment: Physical count reconciliation and Damaged goods recording")
    void testStockAdjustmentAndDamagedRecording() throws Exception {
        // Initial stock = 20
        inventoryRepository.save(Inventory.builder()
                .tenantId("shop-a")
                .variant(variantA)
                .quantity(20)
                .build());

        // Adjust to physical count = 18 (2 units missing / damaged)
        StockAdjustmentRequest adjReq = StockAdjustmentRequest.builder()
                .adjustmentType("DAMAGED")
                .reason("Damaged shoe box water leak")
                .notes("Discovered during quarterly floor inspection")
                .items(List.of(
                        StockAdjustmentItemRequest.builder()
                                .variantId(variantA.getId())
                                .physicalQuantity(18)
                                .notes("2 pairs unsellable due to sole detachment")
                                .build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/inventory/adjustments")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adjReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.adjustmentType").value("DAMAGED"))
                .andExpect(jsonPath("$.data.items[0].systemQuantity").value(20))
                .andExpect(jsonPath("$.data.items[0].physicalQuantity").value(18))
                .andExpect(jsonPath("$.data.items[0].differenceQuantity").value(-2));

        // Verify Inventory balance updated to 18
        Inventory updatedInv = inventoryRepository.findByTenantIdAndVariantId("shop-a", variantA.getId()).orElseThrow();
        assertThat(updatedInv.getQuantity()).isEqualTo(18);

        // Verify movement recorded as DAMAGED
        assertThat(stockMovementRepository.findAll().stream()
                .anyMatch(sm -> sm.getMovementType().equals("DAMAGED") && sm.getQuantity() == 2))
                .isTrue();
    }

    @Test
    @DisplayName("Low stock alert and Out of stock detection based on thresholds")
    void testLowStockAndOutOfStock() throws Exception {
        // Initial stock = 4 (default threshold is 5, so this is LOW_STOCK)
        inventoryRepository.save(Inventory.builder()
                .tenantId("shop-a")
                .variant(variantA)
                .quantity(4)
                .build());

        // 1. Verify Low Stock endpoint returns the item
        mockMvc.perform(get("/api/v1/inventory/low-stock")
                        .header("Authorization", "Bearer " + shopAOwnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].variantId").value(variantA.getId()))
                .andExpect(jsonPath("$.data[0].status").value("LOW_STOCK"));

        // 2. Deplete remaining 4 units
        StockOutRequest depleteReq = StockOutRequest.builder()
                .variantId(variantA.getId())
                .quantity(4)
                .reason("Sold out")
                .build();

        mockMvc.perform(post("/api/v1/inventory/stock-out")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(depleteReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.quantity").value(0))
                .andExpect(jsonPath("$.data.status").value("OUT_OF_STOCK"));

        // 3. Verify Out of Stock endpoint returns the item
        mockMvc.perform(get("/api/v1/inventory/out-of-stock")
                        .header("Authorization", "Bearer " + shopAOwnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].variantId").value(variantA.getId()))
                .andExpect(jsonPath("$.data[0].status").value("OUT_OF_STOCK"));
    }

    @Test
    @DisplayName("Cross-tenant isolation: Shop B cannot mutate or access Shop A inventory")
    void testCrossTenantInventoryBlocked() throws Exception {
        // Shop A has stock for variantA
        inventoryRepository.save(Inventory.builder()
                .tenantId("shop-a")
                .variant(variantA)
                .quantity(50)
                .build());

        // Shop B attempting to Stock In variantA should be REJECTED
        StockInRequest crossReq = StockInRequest.builder()
                .variantId(variantA.getId())
                .quantity(10)
                .reason("Cross tenant attack")
                .build();

        mockMvc.perform(post("/api/v1/inventory/stock-in")
                        .header("Authorization", "Bearer " + shopBOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(crossReq)))
                .andExpect(status().isBadRequest());

        // Shop B's inventory list should not show Shop A's items
        mockMvc.perform(get("/api/v1/inventory")
                        .header("Authorization", "Bearer " + shopBOwnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isEmpty());
    }

    @Test
    @DisplayName("Inventory summary metrics aggregation")
    void testInventorySummary() throws Exception {
        // 20 units of variantA @ sellingPrice $130 = $2600
        inventoryRepository.save(Inventory.builder()
                .tenantId("shop-a")
                .variant(variantA)
                .quantity(20)
                .build());

        mockMvc.perform(get("/api/v1/inventory/summary")
                        .header("Authorization", "Bearer " + shopAOwnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalTrackedVariants").value(1))
                .andExpect(jsonPath("$.data.totalStockUnits").value(20))
                .andExpect(jsonPath("$.data.totalValuation").value(2600.00))
                .andExpect(jsonPath("$.data.inStockCount").value(1))
                .andExpect(jsonPath("$.data.outOfStockCount").value(0));
    }
}

