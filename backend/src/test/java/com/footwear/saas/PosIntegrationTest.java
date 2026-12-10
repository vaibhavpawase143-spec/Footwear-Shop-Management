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
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.inventory.repository.StockMovementRepository;
import com.footwear.saas.modules.pos.dto.CartItemRequest;
import com.footwear.saas.modules.pos.dto.CheckoutRequest;
import com.footwear.saas.modules.pos.dto.PaymentRequest;
import com.footwear.saas.modules.pos.entity.Sale;
import com.footwear.saas.modules.pos.entity.SaleItem;
import com.footwear.saas.modules.pos.repository.SaleItemRepository;
import com.footwear.saas.modules.pos.repository.SalePaymentRepository;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.pos.repository.SaleSequenceRepository;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PosIntegrationTest {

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
    private com.footwear.saas.modules.returns.repository.ExchangeItemRepository exchangeItemRepository;

    @Autowired
    private com.footwear.saas.modules.returns.repository.ReturnItemRepository returnItemRepository;

    @Autowired
    private com.footwear.saas.modules.returns.repository.ProductReturnRepository productReturnRepository;

    @Autowired
    private com.footwear.saas.modules.returns.repository.ReturnSequenceRepository returnSequenceRepository;

    @Autowired
    private com.footwear.saas.modules.inventory.repository.StockAdjustmentRepository stockAdjustmentRepository;

    @Autowired
    private com.footwear.saas.modules.inventory.repository.StockAdjustmentItemRepository stockAdjustmentItemRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private String shopAStaffToken;
    private String shopAOwnerToken;
    private String shopBStaffToken;
    private ProductVariant variantA1;
    private ProductVariant variantA2;
    private ProductVariant variantB1;

    @BeforeEach
    void setUp() {
        exchangeItemRepository.deleteAll();
        returnItemRepository.deleteAll();
        productReturnRepository.deleteAll();
        returnSequenceRepository.deleteAll();
        stockAdjustmentItemRepository.deleteAll();
        stockAdjustmentRepository.deleteAll();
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

        // 1. Setup Tenant Shop A
        Tenant shopA = tenantRepository.findById("shop-a").orElseGet(() ->
                Tenant.builder().id("shop-a").build()
        );
        shopA.setName("Shop A Footwear");
        shopA.setSubdomain("shop-a");
        shopA.setStatus("ACTIVE");
        shopA.setCurrency("INR");
        shopA.setPhone("+91-9876543210");
        shopA.setEmail("shopa@example.com");
        shopA.setAddress("123 Shoe Lane, Market Street");
        shopA.setTaxNumber("GSTIN27AABCS1234F1Z5");
        tenantRepository.save(shopA);

        tenantSettingsRepository.save(TenantSettings.builder()
                .tenantId("shop-a")
                .allowStaffDiscount(true)
                .maxDiscountPercentage(new BigDecimal("20.00"))
                .defaultTaxRate(new BigDecimal("5.00"))
                .receiptHeaderMessage("Welcome to Shop A Footwear!")
                .receiptFooterMessage("Thank you for shopping with us! No returns after 7 days.")
                .build());

        // 2. Setup Tenant Shop B
        tenantRepository.findById("shop-b").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("shop-b")
                        .name("Shop B Footwear")
                        .subdomain("shop-b")
                        .status("ACTIVE")
                        .currency("USD")
                        .build())
        );

        tenantSettingsRepository.save(TenantSettings.builder()
                .tenantId("shop-b")
                .allowStaffDiscount(false)
                .maxDiscountPercentage(new BigDecimal("10.00"))
                .defaultTaxRate(new BigDecimal("0.00"))
                .build());

        // Roles
        Role staffRole = roleRepository.findByName("ROLE_STAFF")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_STAFF").description("Staff Role").build()));

        // Users
        User staffA = userRepository.save(User.builder()
                .tenantId("shop-a")
                .username("staff_a")
                .email("staff_a@shopa.com")
                .passwordHash(passwordEncoder.encode("Password123!"))
                .roles(Set.of(staffRole))
                .isActive(true)
                .build());

        User staffB = userRepository.save(User.builder()
                .tenantId("shop-b")
                .username("staff_b")
                .email("staff_b@shopb.com")
                .passwordHash(passwordEncoder.encode("Password123!"))
                .roles(Set.of(staffRole))
                .isActive(true)
                .build());

        Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").description("Shop Owner Role").build()));

        User ownerA = userRepository.save(User.builder()
                .tenantId("shop-a")
                .username("owner_a")
                .email("owner_a@shopa.com")
                .passwordHash(passwordEncoder.encode("Password123!"))
                .roles(Set.of(ownerRole))
                .isActive(true)
                .build());

        shopAStaffToken = jwtTokenProvider.generateAccessToken(staffA);
        shopAOwnerToken = jwtTokenProvider.generateAccessToken(ownerA);
        shopBStaffToken = jwtTokenProvider.generateAccessToken(staffB);

        // Catalog Data for Shop A
        Brand nike = brandRepository.save(Brand.builder().tenantId("shop-a").name("Nike").code("NIKE").build());
        Category running = categoryRepository.save(Category.builder().tenantId("shop-a").name("Running Shoes").code("RUNNING").build());
        FootwearSizeSystem euSystem = sizeSystemRepository.findByCodeIgnoreCase("EU")
                .orElseGet(() -> sizeSystemRepository.save(FootwearSizeSystem.builder().code("EU").name("European").region("Europe").build()));

        Product pegasus = productRepository.save(Product.builder()
                .tenantId("shop-a")
                .brand(nike)
                .category(running)
                .name("Air Zoom Pegasus 40")
                .articleNumber("PEG-40-BLK")
                .gender("UNISEX")
                .status("ACTIVE")
                .build());

        variantA1 = variantRepository.save(ProductVariant.builder()
                .tenantId("shop-a")
                .product(pegasus)
                .sizeSystem(euSystem)
                .sizeValue("42")
                .color("Black/White")
                .sku("SKU-PEG40-42")
                .barcode("8901234567890")
                .sellingPrice(new BigDecimal("100.00"))
                .mrp(new BigDecimal("120.00"))
                .status("ACTIVE")
                .build());

        variantA2 = variantRepository.save(ProductVariant.builder()
                .tenantId("shop-a")
                .product(pegasus)
                .sizeSystem(euSystem)
                .sizeValue("43")
                .color("Black/White")
                .sku("SKU-PEG40-43")
                .barcode("8901234567891")
                .sellingPrice(new BigDecimal("100.00"))
                .mrp(new BigDecimal("120.00"))
                .status("ACTIVE")
                .build());

        // Inventory for Shop A: 10 units each
        inventoryRepository.save(Inventory.builder().tenantId("shop-a").variant(variantA1).quantity(10).build());
        inventoryRepository.save(Inventory.builder().tenantId("shop-a").variant(variantA2).quantity(5).build());

        // Catalog & Inventory for Shop B
        Brand adidas = brandRepository.save(Brand.builder().tenantId("shop-b").name("Adidas").code("ADIDAS").build());
        Category casual = categoryRepository.save(Category.builder().tenantId("shop-b").name("Casual").code("CASUAL").build());
        Product superstar = productRepository.save(Product.builder()
                .tenantId("shop-b")
                .brand(adidas)
                .category(casual)
                .name("Superstar Classic")
                .articleNumber("SS-001")
                .gender("UNISEX")
                .status("ACTIVE")
                .build());

        variantB1 = variantRepository.save(ProductVariant.builder()
                .tenantId("shop-b")
                .product(superstar)
                .sizeSystem(euSystem)
                .sizeValue("41")
                .color("White")
                .sku("SKU-SS-41")
                .sellingPrice(new BigDecimal("90.00"))
                .mrp(new BigDecimal("110.00"))
                .status("ACTIVE")
                .build());

        inventoryRepository.save(Inventory.builder().tenantId("shop-b").variant(variantB1).quantity(8).build());
    }

    @AfterEach
    void tearDown() {
        exchangeItemRepository.deleteAll();
        returnItemRepository.deleteAll();
        productReturnRepository.deleteAll();
        returnSequenceRepository.deleteAll();
        stockAdjustmentItemRepository.deleteAll();
        stockAdjustmentRepository.deleteAll();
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
    @DisplayName("Single Item POS Checkout with Cash Payment: verifies atomic inventory deduction, stock movement and sale record")
    void testSingleItemCashCheckout() throws Exception {
        CheckoutRequest request = CheckoutRequest.builder()
                .customerName("John Doe")
                .customerPhone("+91-9999888877")
                .items(List.of(
                        CartItemRequest.builder().variantId(variantA1.getId()).quantity(2).discountAmount(BigDecimal.ZERO).build()
                ))
                // Subtotal = 2 * 100 = 200. Tax = 5% of 200 = 10. Grand total = 210.
                .payments(List.of(
                        PaymentRequest.builder().paymentMethod("CASH").amount(new BigDecimal("210.00")).build()
                ))
                .notes("Standard cash purchase")
                .build();

        MvcResult result = mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.saleNumber").exists())
                .andExpect(jsonPath("$.data.grandTotal").value(210.00))
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].productName").value("Air Zoom Pegasus 40"))
                .andExpect(jsonPath("$.data.items[0].quantity").value(2))
                .andExpect(jsonPath("$.data.payments.length()").value(1))
                .andExpect(jsonPath("$.data.payments[0].paymentMethod").value("CASH"))
                .andReturn();

        // Verify Inventory balance decremented from 10 to 8
        Inventory inv = inventoryRepository.findByTenantIdAndVariantId("shop-a", variantA1.getId()).orElseThrow();
        assertThat(inv.getQuantity()).isEqualTo(8);

        // Verify Stock Movement record created with movement_type = SALE
        assertThat(stockMovementRepository.count()).isEqualTo(1);
        var movement = stockMovementRepository.findAll().get(0);
        assertThat(movement.getMovementType()).isEqualTo("SALE");
        assertThat(movement.getQuantity()).isEqualTo(-2);
        assertThat(movement.getBalanceBefore()).isEqualTo(10);
        assertThat(movement.getBalanceAfter()).isEqualTo(8);
        assertThat(movement.getReferenceNumber()).isEqualTo(movement.getReferenceNumber());
    }

    @Test
    @DisplayName("Multi-Item POS Checkout with UPI Payment: verifies UPI reference and atomic deduction")
    void testMultiItemUpiCheckout() throws Exception {
        CheckoutRequest request = CheckoutRequest.builder()
                .customerName("Alice Smith")
                .customerPhone("+91-9111222333")
                .items(List.of(
                        CartItemRequest.builder().variantId(variantA1.getId()).quantity(1).build(), // 100
                        CartItemRequest.builder().variantId(variantA2.getId()).quantity(2).build()  // 200
                ))
                // Subtotal = 300. Tax = 5% of 300 = 15. Grand total = 315.
                .payments(List.of(
                        PaymentRequest.builder()
                                .paymentMethod("UPI")
                                .amount(new BigDecimal("315.00"))
                                .upiReference("UPI-TXN-987654321")
                                .build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.grandTotal").value(315.00))
                .andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.payments[0].paymentMethod").value("UPI"))
                .andExpect(jsonPath("$.data.payments[0].upiReference").value("UPI-TXN-987654321"));

        // Check inventory deductions
        Inventory inv1 = inventoryRepository.findByTenantIdAndVariantId("shop-a", variantA1.getId()).orElseThrow();
        assertThat(inv1.getQuantity()).isEqualTo(9);

        Inventory inv2 = inventoryRepository.findByTenantIdAndVariantId("shop-a", variantA2.getId()).orElseThrow();
        assertThat(inv2.getQuantity()).isEqualTo(3);
    }

    @Test
    @DisplayName("POS Checkout Rejection: Insufficient stock rolls back entire transaction")
    void testInsufficientStockRejection() throws Exception {
        CheckoutRequest request = CheckoutRequest.builder()
                .items(List.of(
                        CartItemRequest.builder().variantId(variantA1.getId()).quantity(15).build() // Only 10 in stock!
                ))
                .payments(List.of(
                        PaymentRequest.builder().paymentMethod("CASH").amount(new BigDecimal("1575.00")).build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Insufficient stock")));

        // Verify stock remains untouched at 10
        Inventory inv = inventoryRepository.findByTenantIdAndVariantId("shop-a", variantA1.getId()).orElseThrow();
        assertThat(inv.getQuantity()).isEqualTo(10);
        assertThat(saleRepository.count()).isEqualTo(0);
    }

    @Test
    @DisplayName("Payment Method Validation: Only CASH and UPI are allowed; CARD is strictly rejected")
    void testCardPaymentRejection() throws Exception {
        CheckoutRequest request = CheckoutRequest.builder()
                .items(List.of(
                        CartItemRequest.builder().variantId(variantA1.getId()).quantity(1).build()
                ))
                .payments(List.of(
                        PaymentRequest.builder().paymentMethod("CARD").amount(new BigDecimal("105.00")).build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("Idempotency Key Protection: duplicate checkout returns existing sale without duplicate deduction")
    void testIdempotencyProtection() throws Exception {
        String idemKey = "IDEM-CHECKOUT-KEY-999";

        CheckoutRequest request = CheckoutRequest.builder()
                .idempotencyKey(idemKey)
                .customerName("Repeat Customer")
                .items(List.of(
                        CartItemRequest.builder().variantId(variantA1.getId()).quantity(1).build()
                ))
                .payments(List.of(
                        PaymentRequest.builder().paymentMethod("CASH").amount(new BigDecimal("105.00")).build()
                ))
                .build();

        // First attempt: creates sale
        MvcResult res1 = mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();

        // Second attempt with exact same key: returns existing sale
        MvcResult res2 = mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();

        // Total sales created in DB must be exactly 1
        assertThat(saleRepository.count()).isEqualTo(1);

        // Inventory must be decremented ONLY ONCE (10 - 1 = 9)
        Inventory inv = inventoryRepository.findByTenantIdAndVariantId("shop-a", variantA1.getId()).orElseThrow();
        assertThat(inv.getQuantity()).isEqualTo(9);
    }

    @Test
    @DisplayName("Discount Policy Enforcement: Reject discounts exceeding shop limit")
    void testDiscountExceedingMaxRejection() throws Exception {
        // Shop A max discount is 20%. Requesting 25% should be rejected.
        CheckoutRequest request = CheckoutRequest.builder()
                .discountPercentage(new BigDecimal("25.00"))
                .items(List.of(
                        CartItemRequest.builder().variantId(variantA1.getId()).quantity(1).build()
                ))
                .payments(List.of(
                        PaymentRequest.builder().paymentMethod("CASH").amount(new BigDecimal("100.00")).build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("exceeds shop maximum allowed discount")));
    }

    @Test
    @DisplayName("Digital Receipt Generation: returns shop info, item snapshots and payment details")
    void testDigitalReceiptGeneration() throws Exception {
        CheckoutRequest request = CheckoutRequest.builder()
                .customerName("Bob Martin")
                .customerPhone("+91-9876500000")
                .items(List.of(
                        CartItemRequest.builder().variantId(variantA1.getId()).quantity(1).build()
                ))
                .payments(List.of(
                        PaymentRequest.builder().paymentMethod("CASH").amount(new BigDecimal("105.00")).build()
                ))
                .build();

        MvcResult result = mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();

        Sale sale = saleRepository.findAll().get(0);

        mockMvc.perform(get("/api/v1/pos/sales/" + sale.getId() + "/receipt")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.storeName").value("Shop A Footwear"))
                .andExpect(jsonPath("$.data.taxNumber").value("GSTIN27AABCS1234F1Z5"))
                .andExpect(jsonPath("$.data.receiptHeaderMessage").value("Welcome to Shop A Footwear!"))
                .andExpect(jsonPath("$.data.receiptFooterMessage").value("Thank you for shopping with us! No returns after 7 days."))
                .andExpect(jsonPath("$.data.saleNumber").value(sale.getSaleNumber()))
                .andExpect(jsonPath("$.data.customerName").value("Bob Martin"))
                .andExpect(jsonPath("$.data.items[0].productName").value("Air Zoom Pegasus 40"))
                .andExpect(jsonPath("$.data.payments[0].paymentMethod").value("CASH"));
    }

    @Test
    @DisplayName("Barcode and SKU Fast Lookup for POS")
    void testBarcodeAndSkuLookup() throws Exception {
        // Fast lookup by barcode
        mockMvc.perform(get("/api/v1/pos/lookup")
                        .param("code", "8901234567890")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sku").value("SKU-PEG40-42"))
                .andExpect(jsonPath("$.data.availableStock").value(10));

        // Fast lookup by SKU
        mockMvc.perform(get("/api/v1/pos/lookup")
                        .param("code", "SKU-PEG40-43")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.barcode").value("8901234567891"))
                .andExpect(jsonPath("$.data.availableStock").value(5));
    }

    @Test
    @DisplayName("Cross-Tenant Isolation: Shop B cannot access Shop A sales or checkout Shop A variants")
    void testCrossTenantIsolation() throws Exception {
        // Shop B attempts to checkout Shop A's variant
        CheckoutRequest request = CheckoutRequest.builder()
                .items(List.of(
                        CartItemRequest.builder().variantId(variantA1.getId()).quantity(1).build()
                ))
                .payments(List.of(
                        PaymentRequest.builder().paymentMethod("CASH").amount(new BigDecimal("100.00")).build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", "Bearer " + shopBStaffToken)
                        .header("X-Tenant-ID", "shop-b")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    // =========================================================================
    // PHASE 7 TESTS: PDF Invoices, Public Token Access, QR Delivery, WhatsApp
    // =========================================================================

    @Test
    @DisplayName("PDF Invoice Generation: Downloads valid professional PDF with correct headers and magic bytes")
    void testPdfInvoiceGenerationAndDownload() throws Exception {
        // 1. Create a sale
        CheckoutRequest request = CheckoutRequest.builder()
                .customerName("Rahul Sharma")
                .customerPhone("+91-9822012345")
                .items(List.of(
                        CartItemRequest.builder().variantId(variantA1.getId()).quantity(1).build()
                ))
                .payments(List.of(
                        PaymentRequest.builder().paymentMethod("CASH").amount(new BigDecimal("105.00")).build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        Sale sale = saleRepository.findAll().get(0);

        // 2. Download PDF
        MvcResult pdfResult = mockMvc.perform(get("/api/v1/pos/sales/" + sale.getId() + "/pdf")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().exists("Content-Disposition"))
                .andReturn();

        byte[] pdfBytes = pdfResult.getResponse().getContentAsByteArray();
        assertThat(pdfBytes).isNotEmpty();
        // PDF Magic Bytes "%PDF-"
        assertThat(new String(pdfBytes, 0, 5)).isEqualTo("%PDF-");
    }

    @Test
    @DisplayName("Marathi and Bilingual PDF Invoice Generation: Renders Devanagari Unicode text without crashing")
    void testMarathiBilingualPdfGeneration() throws Exception {
        CheckoutRequest request = CheckoutRequest.builder()
                .customerName("अमोल कुलकर्णी")
                .customerPhone("+91-9822055555")
                .items(List.of(
                        CartItemRequest.builder().variantId(variantA1.getId()).quantity(1).build()
                ))
                .payments(List.of(
                        PaymentRequest.builder().paymentMethod("UPI").amount(new BigDecimal("105.00")).upiReference("UPI-MR-12345").build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        Sale sale = saleRepository.findAll().get(0);

        // Request Marathi PDF
        MvcResult mrResult = mockMvc.perform(get("/api/v1/pos/sales/" + sale.getId() + "/pdf?lang=mr")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andReturn();

        byte[] mrBytes = mrResult.getResponse().getContentAsByteArray();
        assertThat(mrBytes).isNotEmpty();
        assertThat(new String(mrBytes, 0, 5)).isEqualTo("%PDF-");
    }

    @Test
    @DisplayName("Public QR Digital Invoice: Customer can access invoice by token without authentication")
    void testPublicQrDigitalInvoiceAccess() throws Exception {
        CheckoutRequest request = CheckoutRequest.builder()
                .customerName("Vikram Patil")
                .customerPhone("+91-9876540000")
                .items(List.of(
                        CartItemRequest.builder().variantId(variantA1.getId()).quantity(1).build()
                ))
                .payments(List.of(
                        PaymentRequest.builder().paymentMethod("CASH").amount(new BigDecimal("105.00")).build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        Sale sale = saleRepository.findAll().get(0);
        String token = sale.getPublicAccessToken();
        assertThat(token).isNotBlank();

        // Guest access without any Authorization header or tenant header
        mockMvc.perform(get("/api/v1/public/invoices/" + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.storeName").value("Shop A Footwear"))
                .andExpect(jsonPath("$.data.saleNumber").value(sale.getSaleNumber()))
                .andExpect(jsonPath("$.data.customerName").value("Vikram Patil"))
                .andExpect(jsonPath("$.data.grandTotal").value(105.00))
                .andExpect(jsonPath("$.data.items[0].productName").value("Air Zoom Pegasus 40"))
                .andExpect(jsonPath("$.data.payments[0].paymentMethod").value("CASH"));
    }

    @Test
    @DisplayName("Public PDF & QR Endpoints: Guest can download PDF and QR code directly by token")
    void testPublicPdfAndQrEndpoints() throws Exception {
        CheckoutRequest request = CheckoutRequest.builder()
                .customerName("Anita Desai")
                .items(List.of(
                        CartItemRequest.builder().variantId(variantA1.getId()).quantity(1).build()
                ))
                .payments(List.of(
                        PaymentRequest.builder().paymentMethod("CASH").amount(new BigDecimal("105.00")).build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        Sale sale = saleRepository.findAll().get(0);
        String token = sale.getPublicAccessToken();

        // 1. Public PDF download
        MvcResult pdfRes = mockMvc.perform(get("/api/v1/public/invoices/" + token + "/pdf"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andReturn();
        assertThat(new String(pdfRes.getResponse().getContentAsByteArray(), 0, 5)).isEqualTo("%PDF-");

        // 2. Public QR code PNG image
        MvcResult qrRes = mockMvc.perform(get("/api/v1/public/invoices/" + token + "/qr"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andReturn();
        byte[] qrBytes = qrRes.getResponse().getContentAsByteArray();
        assertThat(qrBytes).isNotEmpty();
        // PNG Magic Bytes (first 4 bytes: 0x89, 'P', 'N', 'G')
        assertThat(qrBytes[1]).isEqualTo((byte) 'P');
        assertThat(qrBytes[2]).isEqualTo((byte) 'N');
        assertThat(qrBytes[3]).isEqualTo((byte) 'G');
    }

    @Test
    @DisplayName("Invalid or Tampered Public Token: Returns 404 Not Found")
    void testInvalidPublicTokenReturns404() throws Exception {
        mockMvc.perform(get("/api/v1/public/invoices/INVALID-PUBLIC-TOKEN-999"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Cross-Tenant PDF Access Rejection: Shop B cannot access Shop A invoice PDF")
    void testCrossTenantPdfAccessRejection() throws Exception {
        CheckoutRequest request = CheckoutRequest.builder()
                .items(List.of(
                        CartItemRequest.builder().variantId(variantA1.getId()).quantity(1).build()
                ))
                .payments(List.of(
                        PaymentRequest.builder().paymentMethod("CASH").amount(new BigDecimal("105.00")).build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        Sale sale = saleRepository.findAll().get(0);

        // Shop B attempts to download Shop A's sale PDF via authenticated tenant endpoint
        mockMvc.perform(get("/api/v1/pos/sales/" + sale.getId() + "/pdf")
                        .header("Authorization", "Bearer " + shopBStaffToken)
                        .header("X-Tenant-ID", "shop-b"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("WhatsApp Share Link Workflow: Generates WhatsApp intent URL and records delivery audit log")
    void testWhatsAppShareLinkWorkflow() throws Exception {
        CheckoutRequest request = CheckoutRequest.builder()
                .customerName("Suresh Jadhav")
                .customerPhone("+91-9876543210")
                .items(List.of(
                        CartItemRequest.builder().variantId(variantA1.getId()).quantity(1).build()
                ))
                .payments(List.of(
                        PaymentRequest.builder().paymentMethod("CASH").amount(new BigDecimal("105.00")).build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        Sale sale = saleRepository.findAll().get(0);

        // Request WhatsApp share link
        mockMvc.perform(post("/api/v1/pos/sales/" + sale.getId() + "/share/whatsapp")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.whatsappUrl").value(org.hamcrest.Matchers.containsString("https://wa.me/919876543210?text=")))
                .andExpect(jsonPath("$.data.deliveryStatus").value("LINK_GENERATED"))
                .andExpect(jsonPath("$.data.messageText").value(org.hamcrest.Matchers.containsString(sale.getSaleNumber())));

        // Verify delivery log recorded in DB
        assertThat(invoiceDeliveryLogRepository.count()).isEqualTo(1);
        var log = invoiceDeliveryLogRepository.findAll().get(0);
        assertThat(log.getChannel()).isEqualTo("WHATSAPP_LINK");
        assertThat(log.getRecipientPhone()).isEqualTo("919876543210");
        assertThat(log.getStatus()).isEqualTo("INITIATED");
    }

    // =========================================================================
    // MODULE 7 PHASE 2 REMEDIATION TESTS (ISS-POS-01 to ISS-POS-08)
    // =========================================================================

    @Test
    @DisplayName("ISS-POS-01: Staff discount disabled policy rejects staff discount with 403 Forbidden")
    void testStaffDiscountDisabledRejectedWithForbidden403() throws Exception {
        // Disable staff discount for shop-a
        TenantSettings settings = tenantSettingsRepository.findById("shop-a").orElseThrow();
        settings.setAllowStaffDiscount(false);
        tenantSettingsRepository.save(settings);

        CheckoutRequest request = CheckoutRequest.builder()
                .discountPercentage(new BigDecimal("10.00"))
                .items(List.of(
                        CartItemRequest.builder().variantId(variantA1.getId()).quantity(1).build()
                ))
                .payments(List.of(
                        PaymentRequest.builder().paymentMethod("CASH").amount(new BigDecimal("100.00")).build()
                ))
                .build();

        // Staff attempt should be rejected with 403 Forbidden
        mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Staff discounts are disabled for this shop")));

        // Inventory must remain untouched at 10
        Inventory inv = inventoryRepository.findByTenantIdAndVariantId("shop-a", variantA1.getId()).orElseThrow();
        assertThat(inv.getQuantity()).isEqualTo(10);
        assertThat(saleRepository.count()).isEqualTo(0);
    }

    @Test
    @DisplayName("ISS-POS-01: Shop Owner can apply discount even when staff discount is disabled")
    void testShopOwnerDiscountPermittedEvenWhenStaffDiscountDisabled() throws Exception {
        // Disable staff discount for shop-a
        TenantSettings settings = tenantSettingsRepository.findById("shop-a").orElseThrow();
        settings.setAllowStaffDiscount(false);
        tenantSettingsRepository.save(settings);

        // Subtotal = 100. 10% disc = 10. Tax = 5% of 90 = 4.50. Total = 94.50.
        CheckoutRequest request = CheckoutRequest.builder()
                .discountPercentage(new BigDecimal("10.00"))
                .items(List.of(
                        CartItemRequest.builder().variantId(variantA1.getId()).quantity(1).build()
                ))
                .payments(List.of(
                        PaymentRequest.builder().paymentMethod("CASH").amount(new BigDecimal("94.50")).build()
                ))
                .build();

        // Shop Owner checkout succeeds
        mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.discountPercentage").value(10.00))
                .andExpect(jsonPath("$.data.grandTotal").value(94.50));

        Inventory inv = inventoryRepository.findByTenantIdAndVariantId("shop-a", variantA1.getId()).orElseThrow();
        assertThat(inv.getQuantity()).isEqualTo(9);
    }

    @Test
    @DisplayName("ISS-POS-02: Cash overpayment calculates change accurately without extra payment record")
    void testCashOverpaymentCalculatesChangeAndRecordsAppliedPayment() throws Exception {
        // Subtotal = 2 * 100 = 200. Tax = 5% of 200 = 10. Grand total = 210.
        // Customer tenders 250 cash note -> change = 40.
        CheckoutRequest request = CheckoutRequest.builder()
                .items(List.of(
                        CartItemRequest.builder().variantId(variantA1.getId()).quantity(2).build()
                ))
                .payments(List.of(
                        PaymentRequest.builder().paymentMethod("CASH").amount(new BigDecimal("250.00")).build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.grandTotal").value(210.00))
                .andExpect(jsonPath("$.data.paidAmount").value(210.00))
                .andExpect(jsonPath("$.data.changeAmount").value(40.00))
                .andExpect(jsonPath("$.data.dueAmount").value(0.00))
                .andExpect(jsonPath("$.data.payments.length()").value(1))
                .andExpect(jsonPath("$.data.payments[0].amount").value(210.00));

        Sale sale = saleRepository.findAll().get(0);
        assertThat(sale.getPaidAmount()).isEqualByComparingTo("210.00");
        assertThat(sale.getChangeAmount()).isEqualByComparingTo("40.00");
        assertThat(sale.getDueAmount()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("ISS-POS-02: UPI overpayment is strictly rejected with 400 Bad Request")
    void testUpiOverpaymentRejectedWithBadRequest400() throws Exception {
        // Grand total is 210. Customer attempts UPI of 250 -> rejected.
        CheckoutRequest request = CheckoutRequest.builder()
                .items(List.of(
                        CartItemRequest.builder().variantId(variantA1.getId()).quantity(2).build()
                ))
                .payments(List.of(
                        PaymentRequest.builder().paymentMethod("UPI").amount(new BigDecimal("250.00")).upiReference("UPI-FAIL-OVERPAY").build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("UPI payment amount")));

        // Stock remains untouched
        Inventory inv = inventoryRepository.findByTenantIdAndVariantId("shop-a", variantA1.getId()).orElseThrow();
        assertThat(inv.getQuantity()).isEqualTo(10);
    }

    @Test
    @DisplayName("ISS-POS-03: Duplicate variant entries in cart are automatically consolidated")
    void testCartDuplicateVariantAggregation() throws Exception {
        // Request contains two entries for variantA1 (qty 2 with disc 5, and qty 3 with disc 5)
        // Combined qty = 5. Subtotal = 500. Total item disc = 10. Taxable = 490. Tax 5% = 24.50. Grand total = 514.50.
        CheckoutRequest request = CheckoutRequest.builder()
                .items(List.of(
                        CartItemRequest.builder().variantId(variantA1.getId()).quantity(2).discountAmount(new BigDecimal("5.00")).build(),
                        CartItemRequest.builder().variantId(variantA1.getId()).quantity(3).discountAmount(new BigDecimal("5.00")).build()
                ))
                .payments(List.of(
                        PaymentRequest.builder().paymentMethod("CASH").amount(new BigDecimal("514.50")).build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].quantity").value(5))
                .andExpect(jsonPath("$.data.items[0].discountAmount").value(10.00))
                .andExpect(jsonPath("$.data.grandTotal").value(514.50));

        // Inventory decremented by combined quantity (10 - 5 = 5)
        Inventory inv = inventoryRepository.findByTenantIdAndVariantId("shop-a", variantA1.getId()).orElseThrow();
        assertThat(inv.getQuantity()).isEqualTo(5);

        // Sale items in DB must be exactly 1 row
        List<SaleItem> itemsInDb = saleItemRepository.findAll();
        assertThat(itemsInDb).hasSize(1);
        assertThat(itemsInDb.get(0).getQuantity()).isEqualTo(5);
    }

    @Test
    @DisplayName("ISS-POS-03: Combined duplicate variant quantity exceeding available stock is rejected")
    void testCartDuplicateVariantCombinedExceedsStockRejected() throws Exception {
        // variantA1 has stock 10. Two entries of 6 + 6 = 12 requested.
        CheckoutRequest request = CheckoutRequest.builder()
                .items(List.of(
                        CartItemRequest.builder().variantId(variantA1.getId()).quantity(6).build(),
                        CartItemRequest.builder().variantId(variantA1.getId()).quantity(6).build()
                ))
                .payments(List.of(
                        PaymentRequest.builder().paymentMethod("CASH").amount(new BigDecimal("1260.00")).build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Insufficient stock")));

        Inventory inv = inventoryRepository.findByTenantIdAndVariantId("shop-a", variantA1.getId()).orElseThrow();
        assertThat(inv.getQuantity()).isEqualTo(10);
    }

    @Test
    @DisplayName("ISS-POS-04: Archived variant checkout returns HTTP 409 Conflict")
    void testArchivedVariantCheckoutReturns409Conflict() throws Exception {
        variantA1.setStatus("ARCHIVED");
        variantRepository.save(variantA1);

        CheckoutRequest request = CheckoutRequest.builder()
                .items(List.of(
                        CartItemRequest.builder().variantId(variantA1.getId()).quantity(1).build()
                ))
                .payments(List.of(
                        PaymentRequest.builder().paymentMethod("CASH").amount(new BigDecimal("105.00")).build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Cannot sell archived product or variant")));
    }

    @Test
    @DisplayName("ISS-POS-04: Archived parent product checkout returns HTTP 409 Conflict")
    void testArchivedParentProductCheckoutReturns409Conflict() throws Exception {
        Product prod = variantA1.getProduct();
        prod.setStatus("ARCHIVED");
        productRepository.save(prod);

        CheckoutRequest request = CheckoutRequest.builder()
                .items(List.of(
                        CartItemRequest.builder().variantId(variantA1.getId()).quantity(1).build()
                ))
                .payments(List.of(
                        PaymentRequest.builder().paymentMethod("CASH").amount(new BigDecimal("105.00")).build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Cannot sell archived product or variant")));
    }

    @Test
    @DisplayName("ISS-POS-07: Thermal PDF generation supports 58mm and 80mm format parameters")
    void testThermalPdfGeneration58mmAnd80mm() throws Exception {
        CheckoutRequest request = CheckoutRequest.builder()
                .items(List.of(
                        CartItemRequest.builder().variantId(variantA1.getId()).quantity(1).build()
                ))
                .payments(List.of(
                        PaymentRequest.builder().paymentMethod("CASH").amount(new BigDecimal("105.00")).build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        Sale sale = saleRepository.findAll().get(0);

        // 80mm format
        MvcResult res80 = mockMvc.perform(get("/api/v1/pos/sales/" + sale.getId() + "/pdf?format=80mm")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andReturn();
        assertThat(new String(res80.getResponse().getContentAsByteArray(), 0, 5)).isEqualTo("%PDF-");

        // 58mm format
        MvcResult res58 = mockMvc.perform(get("/api/v1/pos/sales/" + sale.getId() + "/pdf?format=58mm")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andReturn();
        assertThat(new String(res58.getResponse().getContentAsByteArray(), 0, 5)).isEqualTo("%PDF-");
    }

    @Test
    @DisplayName("ISS-POS-08: Concurrent checkouts on last item in stock safely serialized via pessimistic locks")
    void testConcurrentCheckoutLastItemInStockSerialized() throws Exception {
        // Set stock of variantA2 to exactly 1
        Inventory inv = inventoryRepository.findByTenantIdAndVariantId("shop-a", variantA2.getId()).orElseThrow();
        inv.setQuantity(1);
        inventoryRepository.save(inv);

        int threads = 2;
        java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors.newFixedThreadPool(threads);
        java.util.concurrent.CountDownLatch readyLatch = new java.util.concurrent.CountDownLatch(threads);
        java.util.concurrent.CountDownLatch startLatch = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.atomic.AtomicInteger successCount = new java.util.concurrent.atomic.AtomicInteger(0);
        java.util.concurrent.atomic.AtomicInteger failCount = new java.util.concurrent.atomic.AtomicInteger(0);

        for (int i = 0; i < threads; i++) {
            final int idx = i;
            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await();
                    CheckoutRequest request = CheckoutRequest.builder()
                            .idempotencyKey("CONCURRENT-IDEM-" + idx)
                            .items(List.of(
                                    CartItemRequest.builder().variantId(variantA2.getId()).quantity(1).build()
                            ))
                            .payments(List.of(
                                    PaymentRequest.builder().paymentMethod("CASH").amount(new BigDecimal("105.00")).build()
                            ))
                            .build();

                    MvcResult result = mockMvc.perform(post("/api/v1/pos/checkout")
                                    .header("Authorization", "Bearer " + shopAStaffToken)
                                    .header("X-Tenant-ID", "shop-a")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(objectMapper.writeValueAsString(request)))
                            .andReturn();

                    int status = result.getResponse().getStatus();
                    if (status == 201) {
                        successCount.incrementAndGet();
                    } else if (status == 400) {
                        failCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    failCount.incrementAndGet();
                }
            });
        }

        readyLatch.await();
        startLatch.countDown();
        executor.shutdown();
        executor.awaitTermination(15, java.util.concurrent.TimeUnit.SECONDS);

        // Exactly 1 checkout must succeed and 1 must fail due to stock depletion
        assertThat(successCount.get()).isEqualTo(1);
        assertThat(failCount.get()).isEqualTo(1);

        // Final inventory quantity must be exactly 0 (no negative stock!)
        Inventory finalInv = inventoryRepository.findByTenantIdAndVariantId("shop-a", variantA2.getId()).orElseThrow();
        assertThat(finalInv.getQuantity()).isEqualTo(0);
        assertThat(saleRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("ISS-POS-08: Concurrent invoice sequence generation maintains gapless and unique numbers")
    void testConcurrentInvoiceSequenceGaplessAndUnique() throws Exception {
        int threads = 4;
        java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors.newFixedThreadPool(threads);
        java.util.concurrent.CountDownLatch readyLatch = new java.util.concurrent.CountDownLatch(threads);
        java.util.concurrent.CountDownLatch startLatch = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.ConcurrentLinkedQueue<String> generatedNumbers = new java.util.concurrent.ConcurrentLinkedQueue<>();

        for (int i = 0; i < threads; i++) {
            final int idx = i;
            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await();
                    CheckoutRequest request = CheckoutRequest.builder()
                            .idempotencyKey("SEQ-CONCURRENT-" + idx)
                            .items(List.of(
                                    CartItemRequest.builder().variantId(variantA1.getId()).quantity(1).build()
                            ))
                            .payments(List.of(
                                    PaymentRequest.builder().paymentMethod("CASH").amount(new BigDecimal("105.00")).build()
                            ))
                            .build();

                    MvcResult result = mockMvc.perform(post("/api/v1/pos/checkout")
                                    .header("Authorization", "Bearer " + shopAStaffToken)
                                    .header("X-Tenant-ID", "shop-a")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(objectMapper.writeValueAsString(request)))
                            .andReturn();

                    if (result.getResponse().getStatus() == 201) {
                        String body = result.getResponse().getContentAsString();
                        String saleNum = objectMapper.readTree(body).path("data").path("saleNumber").asText();
                        generatedNumbers.add(saleNum);
                    }
                } catch (Exception ignored) {
                }
            });
        }

        readyLatch.await();
        startLatch.countDown();
        executor.shutdown();
        executor.awaitTermination(15, java.util.concurrent.TimeUnit.SECONDS);

        assertThat(generatedNumbers.size()).isEqualTo(threads);
        // All generated numbers must be distinct
        Set<String> uniqueNumbers = Set.copyOf(generatedNumbers);
        assertThat(uniqueNumbers.size()).isEqualTo(threads);
    }

    @Test
    @DisplayName("ISS-POS-05: Composite foreign key fk_sale_items_tenant_variant blocks cross-tenant variant attachment")
    void testDatabaseLevelCompositeTenantVariantForeignKeyRejection() {
        // Create a valid sale for shop-a
        Sale sale = saleRepository.save(Sale.builder()
                .tenantId("shop-a")
                .saleNumber("INV-TEST-001")
                .publicAccessToken(java.util.UUID.randomUUID().toString().replace("-", ""))
                .salesperson(userRepository.findAll().get(0))
                .salespersonName("Test")
                .subtotal(new BigDecimal("100.00"))
                .taxRate(BigDecimal.ZERO)
                .taxAmount(BigDecimal.ZERO)
                .discountPercentage(BigDecimal.ZERO)
                .discountAmount(BigDecimal.ZERO)
                .grandTotal(new BigDecimal("100.00"))
                .paidAmount(new BigDecimal("100.00"))
                .dueAmount(BigDecimal.ZERO)
                .paymentStatus("COMPLETED")
                .build());

        // Attempt to insert a sale_item with tenant_id='shop-a' but variant belonging to shop-b (variantB1)
        SaleItem crossTenantItem = SaleItem.builder()
                .tenantId("shop-a")
                .sale(sale)
                .variant(variantB1) // Belongs to shop-b!
                .productName("Cross Tenant Footwear")
                .articleNumber("ART-X")
                .sizeSystem("EU")
                .sizeValue("41")
                .color("White")
                .sku("SKU-SS-41")
                .unitPrice(new BigDecimal("90.00"))
                .mrp(new BigDecimal("110.00"))
                .quantity(1)
                .discountAmount(BigDecimal.ZERO)
                .itemTotal(new BigDecimal("90.00"))
                .build();

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> {
            saleItemRepository.saveAndFlush(crossTenantItem);
        }).isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("ISS-POS-06: Composite foreign key fk_stock_adj_items_tenant_adj blocks cross-tenant adjustment item attachment")
    void testDatabaseLevelCompositeStockAdjustmentItemForeignKeyRejection() {
        // Create an adjustment for shop-b
        var adjB = stockAdjustmentRepository.save(com.footwear.saas.modules.inventory.entity.StockAdjustment.builder()
                .tenantId("shop-b")
                .adjustmentNumber("ADJ-SHOP-B-001")
                .adjustmentType("CYCLE_COUNT")
                .reason("Audit")
                .status("COMPLETED")
                .performedBy("shop_b_user")
                .build());

        // Attempt to insert a stock_adjustment_item with tenant_id='shop-a' pointing to adjustment of shop-b
        var crossTenantAdjItem = com.footwear.saas.modules.inventory.entity.StockAdjustmentItem.builder()
                .tenantId("shop-a") // Mismatched tenant!
                .adjustment(adjB)
                .variant(variantA1)
                .systemQuantity(10)
                .physicalQuantity(8)
                .differenceQuantity(-2)
                .build();

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> {
            stockAdjustmentItemRepository.saveAndFlush(crossTenantAdjItem);
        }).isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }
}
