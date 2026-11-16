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
import com.footwear.saas.modules.inventory.entity.Inventory;
import com.footwear.saas.modules.inventory.entity.StockMovement;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.inventory.repository.StockMovementRepository;
import com.footwear.saas.modules.pos.entity.Sale;
import com.footwear.saas.modules.pos.entity.SaleItem;
import com.footwear.saas.modules.pos.entity.SalePayment;
import com.footwear.saas.modules.pos.repository.SaleItemRepository;
import com.footwear.saas.modules.pos.repository.SalePaymentRepository;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.pos.repository.SaleSequenceRepository;
import com.footwear.saas.modules.returns.dto.ExchangeReplacementRequest;
import com.footwear.saas.modules.returns.dto.ProcessExchangeRequest;
import com.footwear.saas.modules.returns.dto.ProcessReturnRequest;
import com.footwear.saas.modules.returns.dto.ReturnItemRequest;
import com.footwear.saas.modules.returns.entity.ProductReturn;
import com.footwear.saas.modules.returns.repository.ExchangeItemRepository;
import com.footwear.saas.modules.returns.repository.ProductReturnRepository;
import com.footwear.saas.modules.returns.repository.ReturnItemRepository;
import com.footwear.saas.modules.returns.repository.ReturnSequenceRepository;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.entity.TenantSettings;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.modules.tenant.repository.TenantSettingsRepository;
import org.junit.jupiter.api.AfterEach;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReturnIntegrationTest {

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
    private SaleRepository saleRepository;

    @Autowired
    private SaleItemRepository saleItemRepository;

    @Autowired
    private SalePaymentRepository salePaymentRepository;

    @Autowired
    private SaleSequenceRepository saleSequenceRepository;

    @Autowired
    private com.footwear.saas.modules.pos.repository.InvoiceDeliveryLogRepository invoiceDeliveryLogRepository;

    @Autowired
    private ProductReturnRepository productReturnRepository;

    @Autowired
    private ReturnItemRepository returnItemRepository;

    @Autowired
    private ExchangeItemRepository exchangeItemRepository;

    @Autowired
    private ReturnSequenceRepository returnSequenceRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private String shopAStaffToken;
    private String shopBStaffToken;
    private User staffA;
    private ProductVariant variantA1;
    private ProductVariant variantA2;
    private ProductVariant variantB1;
    private Sale testSaleA;
    private SaleItem testSaleItemA1;

    @BeforeEach
    void setUp() {
        tearDown();

        // 1. Setup Tenant Shop A
        Tenant shopA = tenantRepository.findById("shop-a").orElseGet(() ->
                Tenant.builder()
                        .id("shop-a")
                        .build()
        );
        shopA.setName("Shop A Shoes");
        shopA.setSubdomain("shop-a");
        shopA.setStatus("ACTIVE");
        shopA.setCurrency("INR");
        shopA.setPhone("+91-9876543210");
        shopA.setEmail("shopa@example.com");
        shopA.setAddress("100 MG Road, Pune");
        shopA.setTaxNumber("GSTIN27AABCS9999F1Z1");
        tenantRepository.save(shopA);

        tenantSettingsRepository.save(TenantSettings.builder()
                .tenantId("shop-a")
                .allowStaffDiscount(true)
                .maxDiscountPercentage(new BigDecimal("25.00"))
                .receiptHeaderMessage("Welcome to Shop A Shoes!")
                .receiptFooterMessage("Thank you for shopping with us! No returns without receipt.")
                .build());

        // 2. Setup Tenant Shop B
        tenantRepository.findById("shop-b").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("shop-b")
                        .name("Shop B Footwear")
                        .subdomain("shop-b")
                        .status("ACTIVE")
                        .currency("INR")
                        .build())
        );

        // 3. Setup Roles & Staff Users
        Role staffRole = roleRepository.findByName("ROLE_STAFF")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_STAFF").description("Staff").build()));

        staffA = userRepository.save(User.builder()
                .tenantId("shop-a")
                .username("staff_a_ret")
                .email("staffa_ret@test.com")
                .firstName("Alice")
                .lastName("Staff")
                .passwordHash(passwordEncoder.encode("Secret123!"))
                .roles(Set.of(staffRole))
                .isActive(true)
                .build());

        User staffB = userRepository.save(User.builder()
                .tenantId("shop-b")
                .username("staff_b_ret")
                .email("staffb_ret@test.com")
                .firstName("Bob")
                .lastName("Staff")
                .passwordHash(passwordEncoder.encode("Secret123!"))
                .roles(Set.of(staffRole))
                .isActive(true)
                .build());

        shopAStaffToken = jwtTokenProvider.generateAccessToken(staffA);
        shopBStaffToken = jwtTokenProvider.generateAccessToken(staffB);

        // 4. Catalog for Shop A
        FootwearSizeSystem euSystem = sizeSystemRepository.findByCodeIgnoreCase("EU").orElseGet(() ->
                sizeSystemRepository.save(FootwearSizeSystem.builder().code("EU").name("European Size").region("Europe").build())
        );

        Brand nike = brandRepository.save(Brand.builder().tenantId("shop-a").name("Nike").code("NIKE").build());
        Category running = categoryRepository.save(Category.builder().tenantId("shop-a").name("Running").code("RUN").build());

        Product airMax = productRepository.save(Product.builder()
                .tenantId("shop-a")
                .brand(nike)
                .category(running)
                .name("Air Max 90")
                .articleNumber("AM-90")
                .gender("MEN")
                .status("ACTIVE")
                .build());

        variantA1 = variantRepository.save(ProductVariant.builder()
                .tenantId("shop-a")
                .product(airMax)
                .sizeSystem(euSystem)
                .sizeValue("42")
                .color("Black")
                .sku("SKU-AM90-42")
                .sellingPrice(new BigDecimal("100.00"))
                .mrp(new BigDecimal("120.00"))
                .status("ACTIVE")
                .build());

        variantA2 = variantRepository.save(ProductVariant.builder()
                .tenantId("shop-a")
                .product(airMax)
                .sizeSystem(euSystem)
                .sizeValue("43")
                .color("Black")
                .sku("SKU-AM90-43")
                .sellingPrice(new BigDecimal("120.00")) // higher price for testing price difference
                .mrp(new BigDecimal("140.00"))
                .status("ACTIVE")
                .build());

        // Inventory for Shop A: variantA1 = 8 units, variantA2 = 5 units
        inventoryRepository.save(Inventory.builder().tenantId("shop-a").variant(variantA1).quantity(8).build());
        inventoryRepository.save(Inventory.builder().tenantId("shop-a").variant(variantA2).quantity(5).build());

        // Catalog & Inventory for Shop B
        Brand puma = brandRepository.save(Brand.builder().tenantId("shop-b").name("Puma").code("PUMA").build());
        Category sneakers = categoryRepository.save(Category.builder().tenantId("shop-b").name("Sneakers").code("SNK").build());
        Product suede = productRepository.save(Product.builder().tenantId("shop-b").brand(puma).category(sneakers).name("Suede Classic").articleNumber("SC-01").gender("UNISEX").status("ACTIVE").build());
        variantB1 = variantRepository.save(ProductVariant.builder().tenantId("shop-b").product(suede).sizeSystem(euSystem).sizeValue("41").color("Red").sku("SKU-SC-41").sellingPrice(new BigDecimal("80.00")).mrp(new BigDecimal("95.00")).status("ACTIVE").build());
        inventoryRepository.save(Inventory.builder().tenantId("shop-b").variant(variantB1).quantity(10).build());

        // 5. Pre-create completed test Sale in Shop A (Customer bought 2 pairs of variantA1 at $100 each = $200)
        testSaleA = saleRepository.save(Sale.builder()
                .tenantId("shop-a")
                .saleNumber("INV-2026-TEST1")
                .publicAccessToken(UUID.randomUUID().toString())
                .salesperson(staffA)
                .salespersonName("Alice Staff")
                .customerName("Rahul Sharma")
                .customerPhone("+91-9876500001")
                .subtotal(new BigDecimal("200.00"))
                .taxRate(BigDecimal.ZERO)
                .taxAmount(BigDecimal.ZERO)
                .discountPercentage(BigDecimal.ZERO)
                .discountAmount(BigDecimal.ZERO)
                .grandTotal(new BigDecimal("200.00"))
                .paymentStatus("COMPLETED")
                .notes("Original sale for return test")
                .build());

        testSaleItemA1 = saleItemRepository.save(SaleItem.builder()
                .sale(testSaleA)
                .tenantId("shop-a")
                .variant(variantA1)
                .productName(airMax.getName())
                .articleNumber(airMax.getArticleNumber())
                .brandName(nike.getName())
                .sizeSystem(euSystem.getCode())
                .sizeValue(variantA1.getSizeValue())
                .color(variantA1.getColor())
                .sku(variantA1.getSku())
                .quantity(2)
                .unitPrice(new BigDecimal("100.00"))
                .mrp(new BigDecimal("120.00"))
                .discountAmount(BigDecimal.ZERO)
                .itemTotal(new BigDecimal("200.00"))
                .build());

        salePaymentRepository.save(SalePayment.builder()
                .sale(testSaleA)
                .tenantId("shop-a")
                .paymentMethod("CASH")
                .amount(new BigDecimal("200.00"))
                .status("COMPLETED")
                .build());
    }

    @AfterEach
    void tearDown() {
        exchangeItemRepository.deleteAll();
        returnItemRepository.deleteAll();
        productReturnRepository.deleteAll();
        returnSequenceRepository.deleteAll();
        invoiceDeliveryLogRepository.deleteAll();
        salePaymentRepository.deleteAll();
        saleItemRepository.deleteAll();
        saleRepository.deleteAll();
        saleSequenceRepository.deleteAll();
        stockMovementRepository.deleteAll();
        inventoryRepository.deleteAll();
        variantRepository.deleteAll();
        productRepository.deleteAll();
        categoryRepository.deleteAll();
        brandRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    @DisplayName("Check Return Eligibility: returns purchased items with remaining returnable quantity")
    void testCheckEligibility_Success() throws Exception {
        mockMvc.perform(get("/api/v1/returns/eligibility/" + testSaleA.getId())
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.saleNumber").value("INV-2026-TEST1"))
                .andExpect(jsonPath("$.data.eligibleForReturn").value(true))
                .andExpect(jsonPath("$.data.items[0].productName").value("Air Max 90"))
                .andExpect(jsonPath("$.data.items[0].purchasedQuantity").value(2))
                .andExpect(jsonPath("$.data.items[0].alreadyReturnedQuantity").value(0))
                .andExpect(jsonPath("$.data.items[0].remainingReturnableQuantity").value(2))
                .andExpect(jsonPath("$.data.items[0].netUnitPrice").value(100.00));
    }

    @Test
    @DisplayName("Full Return with Resalable Product: restores inventory stock and creates RETURN_RESTOCK movement")
    void testFullReturn_ResalableProduct_RestoresInventory() throws Exception {
        ProcessReturnRequest request = ProcessReturnRequest.builder()
                .saleId(testSaleA.getId())
                .items(List.of(ReturnItemRequest.builder()
                        .saleItemId(testSaleItemA1.getId())
                        .quantity(2)
                        .itemCondition("RESALABLE")
                        .conditionNotes("Unused in original box")
                        .build()))
                .refundPaymentMethod("CASH")
                .reason("Customer changed mind")
                .notes("Returned in brand new condition")
                .build();

        mockMvc.perform(post("/api/v1/returns")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.returnType").value("RETURN"))
                .andExpect(jsonPath("$.data.totalReturnAmount").value(200.00))
                .andExpect(jsonPath("$.data.netRefundAmount").value(200.00))
                .andExpect(jsonPath("$.data.refundPaymentMethod").value("CASH"))
                .andExpect(jsonPath("$.data.returnItems[0].restocked").value(true))
                .andExpect(jsonPath("$.data.returnItems[0].quantity").value(2));

        // Verify inventory stock was restored from 8 to 10
        Inventory inventory = inventoryRepository.findByTenantIdAndVariantId("shop-a", variantA1.getId()).orElseThrow();
        assertThat(inventory.getQuantity()).isEqualTo(10);

        // Verify stock movement ledger
        List<StockMovement> movements = stockMovementRepository.findAllByTenantIdAndVariantIdWithDetails("shop-a", variantA1.getId());
        assertThat(movements).isNotEmpty();
        StockMovement latest = movements.get(0);
        assertThat(latest.getMovementType()).isEqualTo("RETURN_RESTOCK");
        assertThat(latest.getQuantity()).isEqualTo(2);
        assertThat(latest.getBalanceBefore()).isEqualTo(8);
        assertThat(latest.getBalanceAfter()).isEqualTo(10);

        // Verify original sale was NOT modified
        Sale untouchedSale = saleRepository.findById(testSaleA.getId()).orElseThrow();
        assertThat(untouchedSale.getGrandTotal()).isEqualByComparingTo("200.00");
        assertThat(untouchedSale.getPaymentStatus()).isEqualTo("COMPLETED");
    }

    @Test
    @DisplayName("Partial Return: returns 1 out of 2 units; verifies eligibility reflects remaining quantity")
    void testPartialReturn_Success() throws Exception {
        ProcessReturnRequest request = ProcessReturnRequest.builder()
                .saleId(testSaleA.getId())
                .items(List.of(ReturnItemRequest.builder()
                        .saleItemId(testSaleItemA1.getId())
                        .quantity(1)
                        .itemCondition("RESALABLE")
                        .build()))
                .refundPaymentMethod("UPI")
                .refundPaymentReference("UPI-REF-RET-01")
                .reason("Size slightly tight on one pair")
                .build();

        mockMvc.perform(post("/api/v1/returns")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.totalReturnAmount").value(100.00))
                .andExpect(jsonPath("$.data.refundPaymentMethod").value("UPI"));

        // Check eligibility now shows remaining returnable = 1
        mockMvc.perform(get("/api/v1/returns/eligibility/" + testSaleA.getId())
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].alreadyReturnedQuantity").value(1))
                .andExpect(jsonPath("$.data.items[0].remainingReturnableQuantity").value(1));
    }

    @Test
    @DisplayName("Prevent Duplicate or Excess Return: rejects returning more than remaining returnable quantity")
    void testPreventDuplicateOrExcessReturn() throws Exception {
        // Return 1 pair first
        ProcessReturnRequest firstReturn = ProcessReturnRequest.builder()
                .saleId(testSaleA.getId())
                .items(List.of(ReturnItemRequest.builder()
                        .saleItemId(testSaleItemA1.getId())
                        .quantity(1)
                        .itemCondition("RESALABLE")
                        .build()))
                .refundPaymentMethod("CASH")
                .reason("First return")
                .build();

        mockMvc.perform(post("/api/v1/returns")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(firstReturn)))
                .andExpect(status().isCreated());

        // Now attempt to return 2 pairs (when only 1 pair remains)
        ProcessReturnRequest excessReturn = ProcessReturnRequest.builder()
                .saleId(testSaleA.getId())
                .items(List.of(ReturnItemRequest.builder()
                        .saleItemId(testSaleItemA1.getId())
                        .quantity(2)
                        .itemCondition("RESALABLE")
                        .build()))
                .refundPaymentMethod("CASH")
                .reason("Excess return attempt")
                .build();

        mockMvc.perform(post("/api/v1/returns")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(excessReturn)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Damaged Product Return: does NOT restore sellable inventory stock, logs RETURN_DAMAGED movement")
    void testDamagedProductReturn_DoesNotRestoreSellableInventory() throws Exception {
        ProcessReturnRequest request = ProcessReturnRequest.builder()
                .saleId(testSaleA.getId())
                .items(List.of(ReturnItemRequest.builder()
                        .saleItemId(testSaleItemA1.getId())
                        .quantity(1)
                        .itemCondition("DAMAGED")
                        .conditionNotes("Sole cracked upon opening")
                        .build()))
                .refundPaymentMethod("CASH")
                .reason("Defective manufacturer sole")
                .build();

        mockMvc.perform(post("/api/v1/returns")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.returnItems[0].itemCondition").value("DAMAGED"))
                .andExpect(jsonPath("$.data.returnItems[0].restocked").value(false));

        // Verify inventory stock remained unchanged at 8
        Inventory inventory = inventoryRepository.findByTenantIdAndVariantId("shop-a", variantA1.getId()).orElseThrow();
        assertThat(inventory.getQuantity()).isEqualTo(8);

        // Verify stock movement was recorded as RETURN_DAMAGED without balance change
        List<StockMovement> movements = stockMovementRepository.findAllByTenantIdAndVariantIdWithDetails("shop-a", variantA1.getId());
        StockMovement latest = movements.get(0);
        assertThat(latest.getMovementType()).isEqualTo("RETURN_DAMAGED");
        assertThat(latest.getBalanceBefore()).isEqualTo(8);
        assertThat(latest.getBalanceAfter()).isEqualTo(8);
    }

    @Test
    @DisplayName("Shoe Size Exchange (Different Size & Higher Price): customer pays difference; replacement stock deducted")
    void testDifferentSizeExchange_CustomerPaysDifference() throws Exception {
        // Customer bought variantA1 (size 42, $100.00), exchanges 1 unit for variantA2 (size 43, $120.00)
        // Customer must pay difference = $20.00
        ProcessExchangeRequest request = ProcessExchangeRequest.builder()
                .saleId(testSaleA.getId())
                .returnItems(List.of(ReturnItemRequest.builder()
                        .saleItemId(testSaleItemA1.getId())
                        .quantity(1)
                        .itemCondition("RESALABLE")
                        .conditionNotes("Size 42 too small")
                        .build()))
                .replacementItems(List.of(ExchangeReplacementRequest.builder()
                        .variantId(variantA2.getId())
                        .quantity(1)
                        .build()))
                .additionalPaymentMethod("CASH")
                .reason("Size exchange from 42 to 43")
                .build();

        mockMvc.perform(post("/api/v1/returns/exchange")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.returnType").value("EXCHANGE"))
                .andExpect(jsonPath("$.data.totalReturnAmount").value(100.00))
                .andExpect(jsonPath("$.data.replacementTotalAmount").value(120.00))
                .andExpect(jsonPath("$.data.additionalPaymentAmount").value(20.00))
                .andExpect(jsonPath("$.data.additionalPaymentMethod").value("CASH"))
                .andExpect(jsonPath("$.data.netRefundAmount").value(0.00));

        // Returned variantA1 stock restored: 8 -> 9
        Inventory invA1 = inventoryRepository.findByTenantIdAndVariantId("shop-a", variantA1.getId()).orElseThrow();
        assertThat(invA1.getQuantity()).isEqualTo(9);

        // Replacement variantA2 stock deducted: 5 -> 4
        Inventory invA2 = inventoryRepository.findByTenantIdAndVariantId("shop-a", variantA2.getId()).orElseThrow();
        assertThat(invA2.getQuantity()).isEqualTo(4);

        // Verify stock movement ledger contains both movements
        List<StockMovement> movementsA1 = stockMovementRepository.findAllByTenantIdAndVariantIdWithDetails("shop-a", variantA1.getId());
        List<StockMovement> movementsA2 = stockMovementRepository.findAllByTenantIdAndVariantIdWithDetails("shop-a", variantA2.getId());
        assertThat(movementsA1.stream().anyMatch(m -> m.getMovementType().equals("RETURN_RESTOCK"))).isTrue();
        assertThat(movementsA2.stream().anyMatch(m -> m.getMovementType().equals("EXCHANGE_OUT"))).isTrue();
    }

    @Test
    @DisplayName("Exchange with Insufficient Replacement Stock: fails atomically with rollback")
    void testExchange_InsufficientReplacementStock_Fails() throws Exception {
        // Set replacement variant inventory quantity to 0
        Inventory invA2 = inventoryRepository.findByTenantIdAndVariantId("shop-a", variantA2.getId()).orElseThrow();
        invA2.setQuantity(0);
        inventoryRepository.save(invA2);

        ProcessExchangeRequest request = ProcessExchangeRequest.builder()
                .saleId(testSaleA.getId())
                .returnItems(List.of(ReturnItemRequest.builder()
                        .saleItemId(testSaleItemA1.getId())
                        .quantity(1)
                        .itemCondition("RESALABLE")
                        .build()))
                .replacementItems(List.of(ExchangeReplacementRequest.builder()
                        .variantId(variantA2.getId())
                        .quantity(1)
                        .build()))
                .additionalPaymentMethod("CASH")
                .reason("Size exchange")
                .build();

        mockMvc.perform(post("/api/v1/returns/exchange")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());

        // Verify returned item stock was NOT incremented due to transaction rollback
        Inventory invA1 = inventoryRepository.findByTenantIdAndVariantId("shop-a", variantA1.getId()).orElseThrow();
        assertThat(invA1.getQuantity()).isEqualTo(8);
    }

    @Test
    @DisplayName("Refund Payment Method Validation: rejects unsupported refund methods")
    void testRefundValidation_InvalidMethod_Fails() throws Exception {
        ProcessReturnRequest request = ProcessReturnRequest.builder()
                .saleId(testSaleA.getId())
                .items(List.of(ReturnItemRequest.builder()
                        .saleItemId(testSaleItemA1.getId())
                        .quantity(1)
                        .itemCondition("RESALABLE")
                        .build()))
                .refundPaymentMethod("BITCOIN") // unsupported
                .reason("Test refund validation")
                .build();

        mockMvc.perform(post("/api/v1/returns")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Idempotency Protection: resending request with same key returns identical result without double-processing")
    void testIdempotency_DuplicateRequest_ReturnsSameResult() throws Exception {
        String idemKey = "IDEM-RET-12345";
        ProcessReturnRequest request = ProcessReturnRequest.builder()
                .saleId(testSaleA.getId())
                .items(List.of(ReturnItemRequest.builder()
                        .saleItemId(testSaleItemA1.getId())
                        .quantity(1)
                        .itemCondition("RESALABLE")
                        .build()))
                .refundPaymentMethod("CASH")
                .reason("Wrong size")
                .idempotencyKey(idemKey)
                .build();

        // First call
        MvcResult res1 = mockMvc.perform(post("/api/v1/returns")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();

        // Duplicate second call
        MvcResult res2 = mockMvc.perform(post("/api/v1/returns")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();

        String body1 = res1.getResponse().getContentAsString();
        String body2 = res2.getResponse().getContentAsString();
        String returnNumber1 = objectMapper.readTree(body1).path("data").path("returnNumber").asText();
        String returnNumber2 = objectMapper.readTree(body2).path("data").path("returnNumber").asText();
        assertThat(returnNumber1).isEqualTo(returnNumber2);
        assertThat(objectMapper.readTree(body1).path("data").path("totalReturnAmount").asDouble())
                .isEqualTo(objectMapper.readTree(body2).path("data").path("totalReturnAmount").asDouble());

        // Inventory must be 9 (only incremented ONCE)
        Inventory inv = inventoryRepository.findByTenantIdAndVariantId("shop-a", variantA1.getId()).orElseThrow();
        assertThat(inv.getQuantity()).isEqualTo(9);
    }

    @Test
    @DisplayName("Tenant Isolation: Shop B staff cannot access or return items from Shop A sale")
    void testTenantIsolation_CrossTenantAccessBlocked() throws Exception {
        ProcessReturnRequest request = ProcessReturnRequest.builder()
                .saleId(testSaleA.getId()) // Shop A sale
                .items(List.of(ReturnItemRequest.builder()
                        .saleItemId(testSaleItemA1.getId())
                        .quantity(1)
                        .itemCondition("RESALABLE")
                        .build()))
                .refundPaymentMethod("CASH")
                .reason("Cross-tenant attempt")
                .build();

        mockMvc.perform(post("/api/v1/returns")
                        .header("Authorization", "Bearer " + shopBStaffToken) // Shop B token
                        .header("X-Tenant-ID", "shop-b")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Get Return Receipt: generates detailed receipt with store branding and refund breakdown")
    void testGetReturnReceipt() throws Exception {
        ProcessReturnRequest request = ProcessReturnRequest.builder()
                .saleId(testSaleA.getId())
                .items(List.of(ReturnItemRequest.builder()
                        .saleItemId(testSaleItemA1.getId())
                        .quantity(1)
                        .itemCondition("RESALABLE")
                        .build()))
                .refundPaymentMethod("CASH")
                .reason("Customer preference")
                .build();

        MvcResult createResult = mockMvc.perform(post("/api/v1/returns")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();

        Long returnId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(get("/api/v1/returns/" + returnId + "/receipt")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.storeName").value("Shop A Shoes"))
                .andExpect(jsonPath("$.data.taxNumber").value("GSTIN27AABCS9999F1Z1"))
                .andExpect(jsonPath("$.data.originalSaleNumber").value("INV-2026-TEST1"))
                .andExpect(jsonPath("$.data.totalReturnAmount").value(100.00))
                .andExpect(jsonPath("$.data.netRefundAmount").value(100.00))
                .andExpect(jsonPath("$.data.returnedItems[0].productName").value("Air Max 90"));
    }
}
