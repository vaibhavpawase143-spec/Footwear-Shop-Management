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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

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
    private String shopAStaffToken;
    private String shopBOwnerToken;
    private ProductVariant variantA;
    private ProductVariant variantB;
    private FootwearSizeSystem euSystem;
    private Product prodA;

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
        Role staffRole = roleRepository.findByName("ROLE_STAFF").orElseGet(() ->
                roleRepository.save(Role.builder().name("ROLE_STAFF").description("Shop Staff").build()));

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

        // Shop A Staff
        User staffA = userRepository.save(User.builder()
                .tenantId("shop-a")
                .username("inv_staff_a")
                .email("inv_staff_a@shop.com")
                .passwordHash(passwordEncoder.encode("Pass123!"))
                .roles(Set.of(staffRole))
                .isActive(true)
                .build());
        shopAStaffToken = jwtTokenProvider.generateAccessToken(staffA);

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

        euSystem = sizeSystemRepository.findByCodeIgnoreCase("EU").orElseThrow();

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

        prodA = productRepository.save(Product.builder()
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

    @Test
    @DisplayName("ISS-INV-01: Concurrent first-time inventory initialization serialized safely")
    void testConcurrentFirstTimeInventoryInitialization() throws Exception {
        // Create a new variant without an inventory row
        ProductVariant freshVariant = variantRepository.save(ProductVariant.builder()
                .tenantId("shop-a")
                .product(prodA)
                .sizeSystem(euSystem)
                .sizeValue("43")
                .color("Triple Black")
                .sku("NK-PEG40-BLK-43")
                .sellingPrice(new BigDecimal("140.00"))
                .mrp(new BigDecimal("160.00"))
                .build());

        int threadCount = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);
        AtomicInteger successCount = new AtomicInteger(0);

        for (int i = 0; i < threadCount; i++) {
            final int qtyToAdd = 10;
            executor.submit(() -> {
                try {
                    startLatch.await();
                    StockInRequest stockInReq = StockInRequest.builder()
                            .variantId(freshVariant.getId())
                            .quantity(qtyToAdd)
                            .reason("Concurrent shipment arrival")
                            .referenceNumber("PO-CONC")
                            .build();

                    mockMvc.perform(post("/api/v1/inventory/stock-in")
                                    .header("Authorization", "Bearer " + shopAOwnerToken)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(objectMapper.writeValueAsString(stockInReq)))
                            .andExpect(status().isOk());

                    successCount.incrementAndGet();
                } catch (Exception e) {
                    // Log failure
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        doneLatch.await();
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(threadCount);

        // Verify total inventory units = 20
        Inventory finalInv = inventoryRepository.findByTenantIdAndVariantId("shop-a", freshVariant.getId()).orElseThrow();
        assertThat(finalInv.getQuantity()).isEqualTo(20);
        assertThat(stockMovementRepository.findByTenantId("shop-a")).hasSize(threadCount);
    }

    @Test
    @DisplayName("ISS-INV-02: Opening stock allowed after prior stockIn and recorded correctly")
    void testOpeningStockAfterPriorStockInSucceeds() throws Exception {
        // 1. Stock In 5 units first without prior opening stock
        StockInRequest stockInReq = StockInRequest.builder()
                .variantId(variantA.getId())
                .quantity(5)
                .reason("Early delivery before formal launch count")
                .referenceNumber("PO-EARLY")
                .build();

        mockMvc.perform(post("/api/v1/inventory/stock-in")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(stockInReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.quantity").value(5));

        // 2. Establish opening stock of 15 units (balance becomes 5 + 15 = 20)
        OpeningStockRequest openingReq = OpeningStockRequest.builder()
                .variantId(variantA.getId())
                .quantity(15)
                .lowStockThreshold(4)
                .notes("Formal opening stock count")
                .build();

        mockMvc.perform(post("/api/v1/inventory/opening-stock")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(openingReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.quantity").value(20))
                .andExpect(jsonPath("$.data.lowStockThreshold").value(4));

        // 3. Second opening stock attempt MUST be rejected
        mockMvc.perform(post("/api/v1/inventory/opening-stock")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(openingReq)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("ISS-INV-03: Inventory adjustments blocked on ARCHIVED variants with 409 Conflict")
    void testArchivedVariantBlockedInAdjustStock() throws Exception {
        // Archive variantA
        variantA.setStatus("ARCHIVED");
        variantRepository.save(variantA);

        StockAdjustmentRequest adjReq = StockAdjustmentRequest.builder()
                .adjustmentType("CORRECTION")
                .reason("Attempted adjustment on discontinued variant")
                .items(List.of(
                        StockAdjustmentItemRequest.builder()
                                .variantId(variantA.getId())
                                .physicalQuantity(5)
                                .build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/inventory/adjustments")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adjReq)))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("ISS-INV-04: Duplicate variant IDs in adjustment items rejected with 400 Bad Request")
    void testDuplicateVariantIdsInAdjustmentRejected() throws Exception {
        StockAdjustmentRequest duplicateReq = StockAdjustmentRequest.builder()
                .adjustmentType("PHYSICAL_COUNT")
                .reason("Batch count audit")
                .items(List.of(
                        StockAdjustmentItemRequest.builder()
                                .variantId(variantA.getId())
                                .physicalQuantity(10)
                                .notes("Line 1")
                                .build(),
                        StockAdjustmentItemRequest.builder()
                                .variantId(variantA.getId())
                                .physicalQuantity(12)
                                .notes("Line 2 duplicate")
                                .build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/inventory/adjustments")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicateReq)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("ISS-INV-05: Zero-difference reconciliation creates adjustment voucher item but NO stock movement")
    void testZeroDifferenceReconciliationAuditVoucherWithoutMovement() throws Exception {
        // Initial inventory = 10
        inventoryRepository.save(Inventory.builder()
                .tenantId("shop-a")
                .variant(variantA)
                .quantity(10)
                .build());

        // Physical count matches system count exactly (10 == 10, diff = 0)
        StockAdjustmentRequest matchReq = StockAdjustmentRequest.builder()
                .adjustmentType("PHYSICAL_COUNT")
                .reason("Quarterly audit confirmed exact physical count match")
                .items(List.of(
                        StockAdjustmentItemRequest.builder()
                                .variantId(variantA.getId())
                                .physicalQuantity(10)
                                .notes("Count matches system record exactly")
                                .build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/inventory/adjustments")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(matchReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.items[0].systemQuantity").value(10))
                .andExpect(jsonPath("$.data.items[0].physicalQuantity").value(10))
                .andExpect(jsonPath("$.data.items[0].differenceQuantity").value(0));

        // Audit voucher item MUST exist in repository
        assertThat(stockAdjustmentItemRepository.count()).isEqualTo(1);

        // Movement ledger MUST NOT contain any 0-quantity movements
        assertThat(stockMovementRepository.count()).isEqualTo(0);
    }

    @Test
    @DisplayName("ISS-INV-06: Stock Adjustment History listing and detail APIs with RBAC and tenant isolation")
    void testStockAdjustmentHistoryApisAndRbac() throws Exception {
        // Initial stock = 15
        inventoryRepository.save(Inventory.builder()
                .tenantId("shop-a")
                .variant(variantA)
                .quantity(15)
                .build());

        // Perform adjustment
        StockAdjustmentRequest adjReq = StockAdjustmentRequest.builder()
                .adjustmentType("PHYSICAL_COUNT")
                .reason("Year-end audit voucher")
                .items(List.of(
                        StockAdjustmentItemRequest.builder()
                                .variantId(variantA.getId())
                                .physicalQuantity(18)
                                .notes("Found 3 extra pairs")
                                .build()
                ))
                .build();

        MvcResult createRes = mockMvc.perform(post("/api/v1/inventory/adjustments")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adjReq)))
                .andExpect(status().isCreated())
                .andReturn();

        StockAdjustmentDto createdDto = objectMapper.readValue(
                objectMapper.readTree(createRes.getResponse().getContentAsString()).get("data").toString(),
                StockAdjustmentDto.class
        );
        Long adjId = createdDto.getId();

        // 1. Owner can list adjustments
        mockMvc.perform(get("/api/v1/inventory/adjustments")
                        .header("Authorization", "Bearer " + shopAOwnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].id").value(adjId))
                .andExpect(jsonPath("$.data.content[0].adjustmentNumber").isNotEmpty());

        // 2. Owner can get adjustment by ID with line items
        mockMvc.perform(get("/api/v1/inventory/adjustments/" + adjId)
                        .header("Authorization", "Bearer " + shopAOwnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(adjId))
                .andExpect(jsonPath("$.data.items[0].systemQuantity").value(15))
                .andExpect(jsonPath("$.data.items[0].physicalQuantity").value(18))
                .andExpect(jsonPath("$.data.items[0].differenceQuantity").value(3));

        // 3. Staff user CANNOT access adjustment history (403 Forbidden)
        mockMvc.perform(get("/api/v1/inventory/adjustments")
                        .header("Authorization", "Bearer " + shopAStaffToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/inventory/adjustments/" + adjId)
                        .header("Authorization", "Bearer " + shopAStaffToken))
                .andExpect(status().isForbidden());

        // 4. Shop B Owner CANNOT access Shop A's adjustment (404 Not Found)
        mockMvc.perform(get("/api/v1/inventory/adjustments/" + adjId)
                        .header("Authorization", "Bearer " + shopBOwnerToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("ISS-INV-08: Financial totalValuation is masked for ROLE_STAFF in inventory summary")
    void testStaffValuationMasking() throws Exception {
        // Initial stock = 20 units of variantA @ $130 = $2600
        inventoryRepository.save(Inventory.builder()
                .tenantId("shop-a")
                .variant(variantA)
                .quantity(20)
                .build());

        // 1. Shop Owner receives full financial valuation ($2600.00)
        mockMvc.perform(get("/api/v1/inventory/summary")
                        .header("Authorization", "Bearer " + shopAOwnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalValuation").value(2600.00))
                .andExpect(jsonPath("$.data.totalStockUnits").value(20));

        // 2. Staff user receives masked null valuation (for financial privacy)
        mockMvc.perform(get("/api/v1/inventory/summary")
                        .header("Authorization", "Bearer " + shopAStaffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalValuation").isEmpty())
                .andExpect(jsonPath("$.data.totalStockUnits").value(20));
    }

    @Test
    @DisplayName("Phase 3 - Gap 1: Batch adjustment rollback midway leaves zero partial records")
    void testBatchAdjustmentRollbackOnMidwayFailure() throws Exception {
        // Initial inventory for variantA = 10
        inventoryRepository.save(Inventory.builder()
                .tenantId("shop-a")
                .variant(variantA)
                .quantity(10)
                .build());

        // Create a second variant in Shop A and mark it ARCHIVED
        ProductVariant variantArchived = variantRepository.save(ProductVariant.builder()
                .tenantId("shop-a")
                .product(prodA)
                .sizeSystem(euSystem)
                .sizeValue("44")
                .color("Volt Green")
                .sku("NK-PEG40-VOLT-44-ARCH")
                .status("ARCHIVED")
                .sellingPrice(new BigDecimal("130.00"))
                .mrp(new BigDecimal("150.00"))
                .build());

        // Multi-item batch adjustment: Item 1 is valid (variantA -> 25), Item 2 fails (variantArchived -> 409 Conflict)
        StockAdjustmentRequest batchReq = StockAdjustmentRequest.builder()
                .adjustmentType("PHYSICAL_COUNT")
                .reason("Batch audit with failing second item")
                .items(List.of(
                        StockAdjustmentItemRequest.builder()
                                .variantId(variantA.getId())
                                .physicalQuantity(25)
                                .notes("Line 1 valid adjustment")
                                .build(),
                        StockAdjustmentItemRequest.builder()
                                .variantId(variantArchived.getId())
                                .physicalQuantity(30)
                                .notes("Line 2 will fail due to archived variant")
                                .build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/inventory/adjustments")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(batchReq)))
                .andExpect(status().isConflict());

        // TRANSACTIONAL ROLLBACK ASSERTIONS:
        // 1. Variant A stock MUST still be 10, NOT 25
        Inventory currentInvA = inventoryRepository.findByTenantIdAndVariantId("shop-a", variantA.getId()).orElseThrow();
        assertThat(currentInvA.getQuantity()).isEqualTo(10);

        // 2. No adjustment voucher header created
        assertThat(stockAdjustmentRepository.count()).isEqualTo(0);

        // 3. No adjustment items created
        assertThat(stockAdjustmentItemRepository.count()).isEqualTo(0);

        // 4. No stock movements created
        assertThat(stockMovementRepository.count()).isEqualTo(0);
    }

    @Test
    @DisplayName("Phase 3 - Gap 2: Archived parent Product blocks all inventory mutations (409 Conflict)")
    void testArchivedParentProductRejectionAcrossAllMutations() throws Exception {
        // Archive the parent Product while variantA remains status ACTIVE
        prodA.setStatus("ARCHIVED");
        productRepository.save(prodA);
        assertThat(variantA.getStatus()).isEqualTo("ACTIVE");

        // 1. setOpeningStock MUST be rejected with 409 Conflict
        OpeningStockRequest openingReq = OpeningStockRequest.builder()
                .variantId(variantA.getId())
                .quantity(10)
                .build();
        mockMvc.perform(post("/api/v1/inventory/opening-stock")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(openingReq)))
                .andExpect(status().isConflict());

        // 2. stockIn MUST be rejected with 409 Conflict
        StockInRequest stockInReq = StockInRequest.builder()
                .variantId(variantA.getId())
                .quantity(10)
                .reason("Receiving for archived product")
                .build();
        mockMvc.perform(post("/api/v1/inventory/stock-in")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(stockInReq)))
                .andExpect(status().isConflict());

        // 3. stockOut MUST be rejected with 409 Conflict
        StockOutRequest stockOutReq = StockOutRequest.builder()
                .variantId(variantA.getId())
                .quantity(5)
                .reason("Transfer for archived product")
                .build();
        mockMvc.perform(post("/api/v1/inventory/stock-out")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(stockOutReq)))
                .andExpect(status().isConflict());

        // 4. adjustStock MUST be rejected with 409 Conflict
        StockAdjustmentRequest adjReq = StockAdjustmentRequest.builder()
                .adjustmentType("PHYSICAL_COUNT")
                .reason("Adjustment for archived product")
                .items(List.of(
                        StockAdjustmentItemRequest.builder()
                                .variantId(variantA.getId())
                                .physicalQuantity(10)
                                .build()
                ))
                .build();
        mockMvc.perform(post("/api/v1/inventory/adjustments")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adjReq)))
                .andExpect(status().isConflict());

        // Verify zero inventory or movement records created
        assertThat(inventoryRepository.findByTenantIdAndVariantId("shop-a", variantA.getId())).isEmpty();
        assertThat(stockMovementRepository.count()).isEqualTo(0);
    }

    @Test
    @DisplayName("Phase 3 - Gap 3: Concurrent opening stock requests serialize; exactly 1 succeeds")
    void testConcurrentDuplicateOpeningStockRequestsSerialized() throws Exception {
        ProductVariant freshVariant = variantRepository.save(ProductVariant.builder()
                .tenantId("shop-a")
                .product(prodA)
                .sizeSystem(euSystem)
                .sizeValue("45")
                .color("Volt Green")
                .sku("NK-PEG40-VOLT-45-CONC")
                .sellingPrice(new BigDecimal("130.00"))
                .mrp(new BigDecimal("150.00"))
                .build());

        int threadCount = 3;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger rejectedCount = new AtomicInteger(0);
        AtomicInteger errorCount = new AtomicInteger(0);

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await();
                    OpeningStockRequest req = OpeningStockRequest.builder()
                            .variantId(freshVariant.getId())
                            .quantity(12)
                            .lowStockThreshold(5)
                            .notes("Concurrent opening stock race")
                            .build();

                    MvcResult result = mockMvc.perform(post("/api/v1/inventory/opening-stock")
                                    .header("Authorization", "Bearer " + shopAOwnerToken)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(objectMapper.writeValueAsString(req)))
                            .andReturn();

                    int httpStatus = result.getResponse().getStatus();
                    if (httpStatus == 201) {
                        successCount.incrementAndGet();
                    } else if (httpStatus == 400 || httpStatus == 409) {
                        rejectedCount.incrementAndGet();
                    } else {
                        errorCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    errorCount.incrementAndGet();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        doneLatch.await();
        executor.shutdown();

        // Exactly one request MUST succeed; remaining MUST be safely rejected (no 500s)
        assertThat(successCount.get()).isEqualTo(1);
        assertThat(rejectedCount.get()).isEqualTo(threadCount - 1);
        assertThat(errorCount.get()).isEqualTo(0);

        // Exactly 1 OPENING_STOCK movement in DB
        List<StockMovementDto> movements = stockMovementRepository.findAllByTenantIdAndVariantIdWithDetails("shop-a", freshVariant.getId())
                .stream().map(sm -> StockMovementDto.builder().movementType(sm.getMovementType()).build()).toList();
        assertThat(movements).hasSize(1);
        assertThat(movements.get(0).getMovementType()).isEqualTo("OPENING_STOCK");

        // Inventory quantity = 12
        Inventory inv = inventoryRepository.findByTenantIdAndVariantId("shop-a", freshVariant.getId()).orElseThrow();
        assertThat(inv.getQuantity()).isEqualTo(12);
    }

    @Test
    @DisplayName("Phase 3 - Gap 4: Cross-tenant mutation protection on opening-stock, stock-out, and adjustment")
    void testCrossTenantMutationRejectionForOpeningStockOutAndAdjustment() throws Exception {
        // Shop A owns variantA with quantity = 20
        inventoryRepository.save(Inventory.builder()
                .tenantId("shop-a")
                .variant(variantA)
                .quantity(20)
                .build());

        // 1. Shop B Owner attempts setOpeningStock on variantA (Shop A's variant)
        OpeningStockRequest crossOpening = OpeningStockRequest.builder()
                .variantId(variantA.getId())
                .quantity(10)
                .build();
        mockMvc.perform(post("/api/v1/inventory/opening-stock")
                        .header("Authorization", "Bearer " + shopBOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(crossOpening)))
                .andExpect(status().isBadRequest());

        // 2. Shop B Owner attempts stockOut on variantA
        StockOutRequest crossStockOut = StockOutRequest.builder()
                .variantId(variantA.getId())
                .quantity(5)
                .reason("Cross-tenant theft attempt")
                .build();
        mockMvc.perform(post("/api/v1/inventory/stock-out")
                        .header("Authorization", "Bearer " + shopBOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(crossStockOut)))
                .andExpect(status().isBadRequest());

        // 3. Shop B Owner attempts adjustStock on variantA
        StockAdjustmentRequest crossAdjustment = StockAdjustmentRequest.builder()
                .adjustmentType("CORRECTION")
                .reason("Cross-tenant adjustment attack")
                .items(List.of(
                        StockAdjustmentItemRequest.builder()
                                .variantId(variantA.getId())
                                .physicalQuantity(0)
                                .build()
                ))
                .build();
        mockMvc.perform(post("/api/v1/inventory/adjustments")
                        .header("Authorization", "Bearer " + shopBOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(crossAdjustment)))
                .andExpect(status().isBadRequest());

        // Verify Shop A's inventory remains exactly 20 and untouched
        Inventory untouchedInvA = inventoryRepository.findByTenantIdAndVariantId("shop-a", variantA.getId()).orElseThrow();
        assertThat(untouchedInvA.getQuantity()).isEqualTo(20);

        // Verify Shop B has NO inventory or stock movement records for variantA
        assertThat(inventoryRepository.findByTenantIdAndVariantId("shop-b", variantA.getId())).isEmpty();
        assertThat(stockMovementRepository.findByTenantId("shop-b")).isEmpty();
    }
}
