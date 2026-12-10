package com.footwear.saas;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.catalog.dto.CreateCategoryRequest;
import com.footwear.saas.modules.catalog.dto.CreateProductRequest;
import com.footwear.saas.modules.catalog.dto.CreateVariantRequest;
import com.footwear.saas.modules.catalog.dto.UpdateVariantRequest;
import com.footwear.saas.modules.catalog.entity.Brand;
import com.footwear.saas.modules.catalog.entity.Category;
import com.footwear.saas.modules.catalog.entity.FootwearSizeSystem;
import com.footwear.saas.modules.catalog.entity.Product;
import com.footwear.saas.modules.catalog.entity.ProductVariant;
import com.footwear.saas.modules.catalog.repository.BrandRepository;
import com.footwear.saas.modules.catalog.repository.CategoryRepository;
import com.footwear.saas.modules.catalog.repository.FootwearSizeRepository;
import com.footwear.saas.modules.catalog.repository.FootwearSizeSystemRepository;
import com.footwear.saas.modules.catalog.repository.ProductRepository;
import com.footwear.saas.modules.catalog.repository.ProductVariantRepository;
import com.footwear.saas.modules.catalog.repository.SizeConversionRepository;
import com.footwear.saas.modules.inventory.entity.Inventory;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.inventory.repository.StockMovementRepository;
import com.footwear.saas.modules.pos.dto.CartItemRequest;
import com.footwear.saas.modules.pos.dto.CheckoutRequest;
import com.footwear.saas.modules.pos.dto.PaymentRequest;
import com.footwear.saas.modules.pos.entity.Sale;
import com.footwear.saas.modules.pos.entity.SaleItem;
import com.footwear.saas.modules.pos.repository.SaleItemRepository;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.pos.service.PosService;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.multitenancy.TenantContext;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Module5CatalogRemediationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TenantRepository tenantRepository;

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
    private PosService posService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private String shopAOwnerToken;
    private String shopAStaffToken;
    private String shopBOwnerToken;
    private FootwearSizeSystem euSizeSystem;
    private User staffUser;

    @BeforeEach
    void setUp() {
        saleItemRepository.deleteAll();
        saleRepository.deleteAll();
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

        // 2. Setup Tenant Shop B
        tenantRepository.findById("shop-b").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("shop-b")
                        .name("Shop B Footwear")
                        .subdomain("shop-b")
                        .status("ACTIVE")
                        .build()));

        Role shopOwnerRole = roleRepository.findByName("ROLE_SHOP_OWNER").orElseThrow();
        Role staffRole = roleRepository.findByName("ROLE_STAFF").orElseThrow();

        // Shop A Owner
        User ownerA = userRepository.save(User.builder()
                .tenantId("shop-a")
                .username("owner_a")
                .email("owner_a@shop.com")
                .passwordHash(passwordEncoder.encode("Pass123!"))
                .roles(Set.of(shopOwnerRole))
                .isActive(true)
                .build());
        shopAOwnerToken = jwtTokenProvider.generateAccessToken(ownerA);

        // Shop A Staff
        staffUser = userRepository.save(User.builder()
                .tenantId("shop-a")
                .username("staff_a")
                .email("staff_a@shop.com")
                .passwordHash(passwordEncoder.encode("Pass123!"))
                .roles(Set.of(staffRole))
                .isActive(true)
                .build());
        shopAStaffToken = jwtTokenProvider.generateAccessToken(staffUser);

        // Shop B Owner
        User ownerB = userRepository.save(User.builder()
                .tenantId("shop-b")
                .username("owner_b")
                .email("owner_b@shop.com")
                .passwordHash(passwordEncoder.encode("Pass123!"))
                .roles(Set.of(shopOwnerRole))
                .isActive(true)
                .build());
        shopBOwnerToken = jwtTokenProvider.generateAccessToken(ownerB);

        euSizeSystem = sizeSystemRepository.findByCodeIgnoreCase("EU").orElseThrow();
    }

    // SCENARIO 1: Product with sales history cannot be hard-deleted (409 Conflict)
    @Test
    @DisplayName("Scenario 1: Product with sales history cannot be hard-deleted (HTTP 409 Conflict)")
    void testProductWithSalesHistoryCannotBeDeleted() throws Exception {
        Brand brand = brandRepository.save(Brand.builder().tenantId("shop-a").name("Nike").code("NIKE").build());
        Category cat = categoryRepository.save(Category.builder().tenantId("shop-a").name("Running").code("RUN").build());
        Product product = productRepository.save(Product.builder()
                .tenantId("shop-a")
                .name("Air Zoom Pegasus")
                .articleNumber("PEG-40")
                .brand(brand)
                .category(cat)
                .status("ACTIVE")
                .build());
        ProductVariant variant = variantRepository.save(ProductVariant.builder()
                .tenantId("shop-a")
                .product(product)
                .sizeSystem(euSizeSystem)
                .sizeValue("42")
                .color("Black")
                .sku("PEG-40-BLK-42")
                .sellingPrice(new BigDecimal("120.00"))
                .mrp(new BigDecimal("140.00"))
                .status("ACTIVE")
                .build());

        // Create sale record linking to this variant
        Sale sale = saleRepository.save(Sale.builder()
                .tenantId("shop-a")
                .saleNumber("INV-2026-00001")
                .publicAccessToken(java.util.UUID.randomUUID().toString())
                .subtotal(new BigDecimal("120.00"))
                .grandTotal(new BigDecimal("120.00"))
                .salesperson(staffUser)
                .salespersonName("staff_a")
                .build());
        saleItemRepository.save(SaleItem.builder()
                .tenantId("shop-a")
                .sale(sale)
                .variant(variant)
                .productName(product.getName())
                .articleNumber(product.getArticleNumber())
                .sizeSystem("EU")
                .sizeValue("42")
                .color("Black")
                .sku(variant.getSku())
                .unitPrice(new BigDecimal("120.00"))
                .mrp(new BigDecimal("140.00"))
                .quantity(1)
                .itemTotal(new BigDecimal("120.00"))
                .build());

        // Attempt hard-deletion of product -> Must return HTTP 409 Conflict
        mockMvc.perform(delete("/api/v1/catalog/products/" + product.getId())
                        .header("Authorization", "Bearer " + shopAOwnerToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("historical business records")));

        // Verify product still exists in database
        assertThat(productRepository.findById(product.getId())).isPresent();
    }

    // SCENARIO 2: Variant with inventory history cannot be hard-deleted (409 Conflict)
    @Test
    @DisplayName("Scenario 2: Variant with inventory history cannot be hard-deleted (HTTP 409 Conflict)")
    void testVariantWithInventoryHistoryCannotBeDeleted() throws Exception {
        Brand brand = brandRepository.save(Brand.builder().tenantId("shop-a").name("Puma").code("PUMA").build());
        Category cat = categoryRepository.save(Category.builder().tenantId("shop-a").name("Casual").code("CAS").build());
        Product product = productRepository.save(Product.builder()
                .tenantId("shop-a")
                .name("Smash V2")
                .articleNumber("PUM-SM-01")
                .brand(brand)
                .category(cat)
                .status("ACTIVE")
                .build());
        ProductVariant variant = variantRepository.save(ProductVariant.builder()
                .tenantId("shop-a")
                .product(product)
                .sizeSystem(euSizeSystem)
                .sizeValue("41")
                .color("White")
                .sku("PUM-SM-WHT-41")
                .sellingPrice(new BigDecimal("60.00"))
                .mrp(new BigDecimal("75.00"))
                .status("ACTIVE")
                .build());

        // Link inventory
        inventoryRepository.save(Inventory.builder()
                .tenantId("shop-a")
                .variant(variant)
                .quantity(10)
                .build());

        // Attempt hard-deletion of variant -> Must return HTTP 409 Conflict
        mockMvc.perform(delete("/api/v1/catalog/variants/" + variant.getId())
                        .header("Authorization", "Bearer " + shopAOwnerToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("historical business records")));

        // Verify variant still exists
        assertThat(variantRepository.findById(variant.getId())).isPresent();
    }

    // SCENARIO 3: Historical records remain accessible after archival
    @Test
    @DisplayName("Scenario 3: Historical records remain accessible after product archival")
    void testHistoricalRecordsAccessibleAfterArchival() throws Exception {
        Brand brand = brandRepository.save(Brand.builder().tenantId("shop-a").name("Adidas").code("ADIDAS").build());
        Category cat = categoryRepository.save(Category.builder().tenantId("shop-a").name("Sports").code("SPT").build());
        Product product = productRepository.save(Product.builder()
                .tenantId("shop-a")
                .name("Superstar")
                .articleNumber("ADI-SUP-01")
                .brand(brand)
                .category(cat)
                .status("ACTIVE")
                .build());
        ProductVariant variant = variantRepository.save(ProductVariant.builder()
                .tenantId("shop-a")
                .product(product)
                .sizeSystem(euSizeSystem)
                .sizeValue("43")
                .color("White Black")
                .sku("ADI-SUP-WB-43")
                .sellingPrice(new BigDecimal("90.00"))
                .mrp(new BigDecimal("110.00"))
                .status("ACTIVE")
                .build());

        // Archive product via API
        mockMvc.perform(post("/api/v1/catalog/products/" + product.getId() + "/archive")
                        .header("Authorization", "Bearer " + shopAOwnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ARCHIVED"));

        // Verify variant was also cascaded to ARCHIVED
        ProductVariant updatedVariant = variantRepository.findById(variant.getId()).orElseThrow();
        assertThat(updatedVariant.getStatus()).isEqualTo("ARCHIVED");

        // Verify historical lookup / retrieval still works
        mockMvc.perform(get("/api/v1/catalog/products/" + product.getId())
                        .header("Authorization", "Bearer " + shopAOwnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Superstar"))
                .andExpect(jsonPath("$.data.status").value("ARCHIVED"));
    }

    // SCENARIO 4: Archived products cannot be selected for new billing
    @Test
    @DisplayName("Scenario 4: Archived products and variants cannot be selected for new POS checkout")
    void testArchivedProductsCannotBeBilled() {
        TenantContext.setTenantId("shop-a");
        try {
            Brand brand = brandRepository.save(Brand.builder().tenantId("shop-a").name("Reebok").code("RBK").build());
            Category cat = categoryRepository.save(Category.builder().tenantId("shop-a").name("Fitness").code("FIT").build());
            Product product = productRepository.save(Product.builder()
                    .tenantId("shop-a")
                    .name("Nano X2")
                    .articleNumber("RBK-NANO-X2")
                    .brand(brand)
                    .category(cat)
                    .status("ARCHIVED") // Archived Product
                    .build());
            ProductVariant variant = variantRepository.save(ProductVariant.builder()
                    .tenantId("shop-a")
                    .product(product)
                    .sizeSystem(euSizeSystem)
                    .sizeValue("42")
                    .color("Black")
                    .sku("RBK-NANO-BLK-42")
                    .sellingPrice(new BigDecimal("110.00"))
                    .mrp(new BigDecimal("130.00"))
                    .status("ARCHIVED") // Archived Variant
                    .build());
            inventoryRepository.save(Inventory.builder()
                    .tenantId("shop-a")
                    .variant(variant)
                    .quantity(5)
                    .build());

            CheckoutRequest checkoutReq = CheckoutRequest.builder()
                    .items(List.of(CartItemRequest.builder()
                            .variantId(variant.getId())
                            .quantity(1)
                            .build()))
                    .payments(List.of(PaymentRequest.builder()
                            .paymentMethod("CASH")
                            .amount(new BigDecimal("110.00"))
                            .build()))
                    .build();

            // POS checkout must throw IllegalArgumentException blocking sale of archived variant
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                    posService.checkout(checkoutReq, staffUser.getId(), "staff_a", null));
            assertThat(ex.getMessage()).contains("Cannot sell archived product or variant");
        } finally {
            TenantContext.clear();
        }
    }

    // SCENARIO 5: Staff cannot create products (403 Forbidden)
    @Test
    @DisplayName("Scenario 5: Staff role cannot create products (HTTP 403 Forbidden)")
    void testStaffCannotCreateProduct() throws Exception {
        Brand brand = brandRepository.save(Brand.builder().tenantId("shop-a").name("Bata").code("BATA").build());
        Category cat = categoryRepository.save(Category.builder().tenantId("shop-a").name("Formal").code("FOR").build());

        CreateProductRequest req = CreateProductRequest.builder()
                .name("Bata Oxford")
                .articleNumber("BAT-OX-01")
                .brandId(brand.getId())
                .categoryId(cat.getId())
                .gender("MEN")
                .build();

        mockMvc.perform(post("/api/v1/catalog/products")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }

    // SCENARIO 6: Staff cannot modify selling prices or MRP (403 Forbidden)
    @Test
    @DisplayName("Scenario 6: Staff role cannot modify selling prices or MRP on variants (HTTP 403 Forbidden)")
    void testStaffCannotModifyVariantPrices() throws Exception {
        Brand brand = brandRepository.save(Brand.builder().tenantId("shop-a").name("Clarks").code("CLARKS").build());
        Category cat = categoryRepository.save(Category.builder().tenantId("shop-a").name("Loafers").code("LOA").build());
        Product product = productRepository.save(Product.builder()
                .tenantId("shop-a")
                .name("Desert Boot")
                .articleNumber("CLK-DB-01")
                .brand(brand)
                .category(cat)
                .build());
        ProductVariant variant = variantRepository.save(ProductVariant.builder()
                .tenantId("shop-a")
                .product(product)
                .sizeSystem(euSizeSystem)
                .sizeValue("42")
                .color("Brown")
                .sku("CLK-DB-BRN-42")
                .sellingPrice(new BigDecimal("150.00"))
                .mrp(new BigDecimal("180.00"))
                .status("ACTIVE")
                .build());

        UpdateVariantRequest updateReq = UpdateVariantRequest.builder()
                .sellingPrice(new BigDecimal("50.00")) // Attempted price drop by staff
                .mrp(new BigDecimal("180.00"))
                .build();

        mockMvc.perform(put("/api/v1/catalog/variants/" + variant.getId())
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isForbidden());
    }

    // SCENARIO 7: Shop Owner can perform authorized catalog operations
    @Test
    @DisplayName("Scenario 7: Shop Owner can create products and modify variant prices")
    void testShopOwnerCanCreateAndModifyCatalog() throws Exception {
        Brand brand = brandRepository.save(Brand.builder().tenantId("shop-a").name("Woodland").code("WOOD").build());
        Category cat = categoryRepository.save(Category.builder().tenantId("shop-a").name("Boots").code("BOOT").build());

        CreateProductRequest req = CreateProductRequest.builder()
                .name("Trekker Pro")
                .articleNumber("WDL-TRK-01")
                .brandId(brand.getId())
                .categoryId(cat.getId())
                .gender("MEN")
                .build();

        MvcResult result = mockMvc.perform(post("/api/v1/catalog/products")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("Trekker Pro"))
                .andReturn();

        Long prodId = objectMapper.readTree(result.getResponse().getContentAsString()).get("data").get("id").asLong();

        CreateVariantRequest varReq = CreateVariantRequest.builder()
                .sizeSystemId(euSizeSystem.getId())
                .sizeValue("43")
                .color("Khaki")
                .sellingPrice(new BigDecimal("199.99"))
                .mrp(new BigDecimal("249.99"))
                .build();

        mockMvc.perform(post("/api/v1/catalog/variants/products/" + prodId)
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(varReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.sku").value("WDL-TRK-01-KHAK-43"))
                .andExpect(jsonPath("$.data.sellingPrice").value(199.99));
    }

    // SCENARIO 8: Backend-generated SKUs remain unique under concurrent creation
    @Test
    @DisplayName("Scenario 8: Backend-generated SKUs remain unique under concurrent variant creation")
    void testConcurrentBackendSkuGeneration() throws Exception {
        Brand brand = brandRepository.save(Brand.builder().tenantId("shop-a").name("Asics").code("ASICS").build());
        Category cat = categoryRepository.save(Category.builder().tenantId("shop-a").name("Kayano").code("KAY").build());
        Product product = productRepository.save(Product.builder()
                .tenantId("shop-a")
                .name("Gel Kayano 30")
                .articleNumber("ASC-KAY-30")
                .brand(brand)
                .category(cat)
                .build());

        int threads = 4;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch latch = new CountDownLatch(threads);
        AtomicInteger successCount = new AtomicInteger(0);

        for (int i = 0; i < threads; i++) {
            final int index = i;
            executor.submit(() -> {
                try {
                    CreateVariantRequest varReq = CreateVariantRequest.builder()
                            .sizeSystemId(euSizeSystem.getId())
                            .sizeValue(String.valueOf(40 + index)) // different sizes, SKU omitted
                            .color("Blue")
                            .sellingPrice(new BigDecimal("160.00"))
                            .mrp(new BigDecimal("180.00"))
                            .build();

                    mockMvc.perform(post("/api/v1/catalog/variants/products/" + product.getId())
                                    .header("Authorization", "Bearer " + shopAOwnerToken)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(objectMapper.writeValueAsString(varReq)))
                            .andExpect(status().isCreated());

                    successCount.incrementAndGet();
                } catch (Exception e) {
                    // exception caught
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await();
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(threads);
        List<ProductVariant> variants = variantRepository.findAllByProductIdAndTenantId(product.getId(), "shop-a");
        assertThat(variants).hasSize(threads);
        long distinctSkus = variants.stream().map(ProductVariant::getSku).distinct().count();
        assertThat(distinctSkus).isEqualTo(threads);
    }

    // SCENARIO 9: Duplicate SKU is rejected
    @Test
    @DisplayName("Scenario 9: Manually supplied duplicate SKU is rejected")
    void testDuplicateSkuRejected() throws Exception {
        Brand brand = brandRepository.save(Brand.builder().tenantId("shop-a").name("Vans").code("VANS").build());
        Category cat = categoryRepository.save(Category.builder().tenantId("shop-a").name("Skate").code("SKT").build());
        Product product = productRepository.save(Product.builder()
                .tenantId("shop-a")
                .name("Old Skool")
                .articleNumber("VNS-OS-01")
                .brand(brand)
                .category(cat)
                .build());

        CreateVariantRequest req1 = CreateVariantRequest.builder()
                .sizeSystemId(euSizeSystem.getId())
                .sizeValue("41")
                .color("Black")
                .sku("VNS-UNIQUE-SKU")
                .sellingPrice(new BigDecimal("70.00"))
                .mrp(new BigDecimal("80.00"))
                .build();

        mockMvc.perform(post("/api/v1/catalog/variants/products/" + product.getId())
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req1)))
                .andExpect(status().isCreated());

        CreateVariantRequest req2 = CreateVariantRequest.builder()
                .sizeSystemId(euSizeSystem.getId())
                .sizeValue("42")
                .color("Red")
                .sku("VNS-UNIQUE-SKU") // Duplicate SKU
                .sellingPrice(new BigDecimal("70.00"))
                .mrp(new BigDecimal("80.00"))
                .build();

        mockMvc.perform(post("/api/v1/catalog/variants/products/" + product.getId())
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req2)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("already exists")));
    }

    // SCENARIO 10: Size conversion values match the database source of truth
    @Test
    @DisplayName("Scenario 10: Size conversion values match database source of truth (EU 42 -> UK 7.5, US_MENS 8.5)")
    void testSizeConversionsMatchDatabase() throws Exception {
        mockMvc.perform(get("/api/v1/catalog/sizes/conversions?fromSystem=EU&sizeValue=42")
                        .header("Authorization", "Bearer " + shopAOwnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.toSystemCode == 'UK' && @.toSizeValue == '7.5')]").exists())
                .andExpect(jsonPath("$.data[?(@.toSystemCode == 'US_MENS' && @.toSizeValue == '8.5')]").exists())
                .andExpect(jsonPath("$.data[?(@.toSystemCode == 'CM' && @.toSizeValue == '26.5')]").exists());
    }

    // SCENARIO 11: Invalid sizes are rejected
    @Test
    @DisplayName("Scenario 11: Invalid or unsupported size conversion query is rejected")
    void testInvalidSizeRejected() throws Exception {
        // Querying non-existent size value '999' on EU system
        mockMvc.perform(get("/api/v1/catalog/sizes/conversions?fromSystem=EU&sizeValue=999")
                        .header("Authorization", "Bearer " + shopAOwnerToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Invalid or unsupported size value")));

        // Querying non-existent system
        mockMvc.perform(get("/api/v1/catalog/sizes/conversions?fromSystem=INVALID_SYS&sizeValue=42")
                        .header("Authorization", "Bearer " + shopAOwnerToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Unsupported footwear size system")));
    }

    // SCENARIO 12: Barcode formats and checksums are validated correctly
    @Test
    @DisplayName("Scenario 12: Barcode formats (EAN-13, UPC-A, Code-128) and checksums validated correctly")
    void testBarcodeValidation() throws Exception {
        Brand brand = brandRepository.save(Brand.builder().tenantId("shop-a").name("Skechers").code("SKX").build());
        Category cat = categoryRepository.save(Category.builder().tenantId("shop-a").name("Walking").code("WLK").build());
        Product product = productRepository.save(Product.builder()
                .tenantId("shop-a")
                .name("Go Walk 6")
                .articleNumber("SKX-GW6-01")
                .brand(brand)
                .category(cat)
                .build());

        // 1. Valid EAN-13 (8901234567890 has valid checksum 0) -> ACCEPTED
        CreateVariantRequest ean13Req = CreateVariantRequest.builder()
                .sizeSystemId(euSizeSystem.getId())
                .sizeValue("41")
                .color("Grey")
                .sku("SKX-GW6-41")
                .barcode("8901234567890")
                .sellingPrice(new BigDecimal("80.00"))
                .mrp(new BigDecimal("95.00"))
                .build();
        mockMvc.perform(post("/api/v1/catalog/variants/products/" + product.getId())
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ean13Req)))
                .andExpect(status().isCreated());

        // 2. Invalid EAN-13 checksum (8901234567899 has bad checksum) -> REJECTED
        CreateVariantRequest badEan13Req = CreateVariantRequest.builder()
                .sizeSystemId(euSizeSystem.getId())
                .sizeValue("42")
                .color("Grey")
                .sku("SKX-GW6-42")
                .barcode("8901234567899") // Bad checksum
                .sellingPrice(new BigDecimal("80.00"))
                .mrp(new BigDecimal("95.00"))
                .build();
        mockMvc.perform(post("/api/v1/catalog/variants/products/" + product.getId())
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badEan13Req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Invalid barcode format or checksum")));

        // 3. Valid UPC-A (012345678905 has valid checksum 5) -> ACCEPTED
        CreateVariantRequest upcaReq = CreateVariantRequest.builder()
                .sizeSystemId(euSizeSystem.getId())
                .sizeValue("43")
                .color("Grey")
                .sku("SKX-GW6-43")
                .barcode("012345678905")
                .sellingPrice(new BigDecimal("80.00"))
                .mrp(new BigDecimal("95.00"))
                .build();
        mockMvc.perform(post("/api/v1/catalog/variants/products/" + product.getId())
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(upcaReq)))
                .andExpect(status().isCreated());

        // 4. Valid Code-128 alphanumeric (SKX-GW6-BLK-44) -> ACCEPTED
        CreateVariantRequest c128Req = CreateVariantRequest.builder()
                .sizeSystemId(euSizeSystem.getId())
                .sizeValue("44")
                .color("Grey")
                .sku("SKX-GW6-44")
                .barcode("SKX-CODE128-44")
                .sellingPrice(new BigDecimal("80.00"))
                .mrp(new BigDecimal("95.00"))
                .build();
        mockMvc.perform(post("/api/v1/catalog/variants/products/" + product.getId())
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(c128Req)))
                .andExpect(status().isCreated());
    }

    // SCENARIO 13: Duplicate category names are rejected within the same tenant (409 Conflict)
    @Test
    @DisplayName("Scenario 13: Duplicate category names are rejected within the same tenant (HTTP 409 Conflict)")
    void testDuplicateCategoryNameRejected() throws Exception {
        CreateCategoryRequest req1 = CreateCategoryRequest.builder()
                .name("Sneakers")
                .code("SNK-01")
                .build();

        mockMvc.perform(post("/api/v1/catalog/categories")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req1)))
                .andExpect(status().isCreated());

        // Same category name with different code in Shop A -> Must return HTTP 409 Conflict
        CreateCategoryRequest req2 = CreateCategoryRequest.builder()
                .name("sneakers") // Case-insensitive duplicate
                .code("SNK-02")
                .build();

        mockMvc.perform(post("/api/v1/catalog/categories")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req2)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("already exists")));
    }

    // SCENARIO 14: Same category name is permitted across different tenants
    @Test
    @DisplayName("Scenario 14: Same category name is permitted across different tenants (Multi-Tenant Isolation)")
    void testSameCategoryAcrossDifferentTenants() throws Exception {
        CreateCategoryRequest req = CreateCategoryRequest.builder()
                .name("Sandals")
                .code("SND")
                .build();

        // Create in Shop A
        mockMvc.perform(post("/api/v1/catalog/categories")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("Sandals"));

        // Create in Shop B -> Must succeed
        mockMvc.perform(post("/api/v1/catalog/categories")
                        .header("Authorization", "Bearer " + shopBOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("Sandals"));
    }

    // SCENARIO 15: Cross-tenant access is rejected
    @Test
    @DisplayName("Scenario 15: Cross-tenant access and mutation is strictly rejected")
    void testCrossTenantAccessRejected() throws Exception {
        Brand brandA = brandRepository.save(Brand.builder().tenantId("shop-a").name("Fila").code("FILA").build());
        Category catA = categoryRepository.save(Category.builder().tenantId("shop-a").name("Court").code("CRT").build());
        Product prodA = productRepository.save(Product.builder()
                .tenantId("shop-a")
                .name("Disruptor")
                .articleNumber("FIL-DIS-01")
                .brand(brandA)
                .category(catA)
                .build());

        // Shop B attempts to archive Shop A's product -> Rejected (400 Bad Request / Not Found)
        mockMvc.perform(post("/api/v1/catalog/products/" + prodA.getId() + "/archive")
                        .header("Authorization", "Bearer " + shopBOwnerToken))
                .andExpect(status().isBadRequest());

        // Shop B attempts to delete Shop A's product -> Rejected
        mockMvc.perform(delete("/api/v1/catalog/products/" + prodA.getId())
                        .header("Authorization", "Bearer " + shopBOwnerToken))
                .andExpect(status().isBadRequest());

        // Product in Shop A remains untouched
        Product persisted = productRepository.findById(prodA.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo("ACTIVE");
    }

    // SCENARIO 16: Manual duplicate SKU is rejected with HTTP 409 Conflict
    @Test
    @DisplayName("Scenario 16: Manual duplicate SKU creation returns HTTP 409 Conflict")
    void testManualDuplicateSkuReturns409Conflict() throws Exception {
        Brand brand = brandRepository.save(Brand.builder().tenantId("shop-a").name("Asics").code("ASICS").build());
        Category cat = categoryRepository.save(Category.builder().tenantId("shop-a").name("Running").code("RUN").build());
        Product product = productRepository.save(Product.builder()
                .tenantId("shop-a")
                .name("Gel Kayano 30")
                .articleNumber("KAY-30")
                .brand(brand)
                .category(cat)
                .build());

        CreateVariantRequest firstReq = CreateVariantRequest.builder()
                .sizeSystemId(euSizeSystem.getId())
                .sizeValue("42")
                .color("Blue")
                .sku("KAY-30-MANUAL-SKU")
                .sellingPrice(new BigDecimal("150.00"))
                .mrp(new BigDecimal("180.00"))
                .build();

        mockMvc.perform(post("/api/v1/catalog/variants/products/" + product.getId())
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(firstReq)))
                .andExpect(status().isCreated());

        // Attempt second variant with same SKU
        CreateVariantRequest duplicateReq = CreateVariantRequest.builder()
                .sizeSystemId(euSizeSystem.getId())
                .sizeValue("43")
                .color("Red")
                .sku("KAY-30-MANUAL-SKU")
                .sellingPrice(new BigDecimal("150.00"))
                .mrp(new BigDecimal("180.00"))
                .build();

        mockMvc.perform(post("/api/v1/catalog/variants/products/" + product.getId())
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicateReq)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("already exists")));
    }

    // SCENARIO 17: Concurrent variant creation with auto-generated SKU safely serializes without collision or 500
    @Test
    @DisplayName("Scenario 17: Concurrent variant creation safely serializes via pessimistic write lock on product")
    void testConcurrentVariantCreationSafelySerialized() throws Exception {
        Brand brand = brandRepository.save(Brand.builder().tenantId("shop-a").name("Mizuno").code("MIZUNO").build());
        Category cat = categoryRepository.save(Category.builder().tenantId("shop-a").name("Track").code("TRK").build());
        Product product = productRepository.save(Product.builder()
                .tenantId("shop-a")
                .name("Wave Rider")
                .articleNumber("WAVE-RIDER")
                .brand(brand)
                .category(cat)
                .build());

        int threadCount = 4;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch finishLatch = new CountDownLatch(threadCount);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger error500Count = new AtomicInteger(0);

        String[] sizes = {"40", "41", "42", "43"};

        for (int i = 0; i < threadCount; i++) {
            final String sizeVal = sizes[i];
            executor.submit(() -> {
                try {
                    startLatch.await();
                    CreateVariantRequest req = CreateVariantRequest.builder()
                            .sizeSystemId(euSizeSystem.getId())
                            .sizeValue(sizeVal)
                            .color("Navy")
                            .sku(null)
                            .sellingPrice(new BigDecimal("110.00"))
                            .mrp(new BigDecimal("130.00"))
                            .build();

                    MvcResult result = mockMvc.perform(post("/api/v1/catalog/variants/products/" + product.getId())
                                    .header("Authorization", "Bearer " + shopAOwnerToken)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(objectMapper.writeValueAsString(req)))
                            .andReturn();

                    int status = result.getResponse().getStatus();
                    if (status == 201) {
                        successCount.incrementAndGet();
                    } else if (status == 500) {
                        error500Count.incrementAndGet();
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                } finally {
                    finishLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        finishLatch.await(10, java.util.concurrent.TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(error500Count.get()).isEqualTo(0);
        assertThat(successCount.get()).isEqualTo(threadCount);

        List<ProductVariant> variants = variantRepository.findAllByProductIdAndTenantId(product.getId(), "shop-a");
        assertThat(variants).hasSize(threadCount);
        Set<String> skus = new java.util.HashSet<>();
        for (ProductVariant v : variants) {
            assertThat(skus.add(v.getSku())).as("Duplicate SKU detected: " + v.getSku()).isTrue();
        }
    }

    // SCENARIO 18: Database FK constraint ON DELETE RESTRICT on inventory blocks deletion (HTTP 409 Conflict)
    @Test
    @DisplayName("Scenario 18: Database foreign key constraint ON DELETE RESTRICT prevents variant deletion (HTTP 409 Conflict)")
    void testDatabaseFkConstraintBlocksVariantDeletion() throws Exception {
        Brand brand = brandRepository.save(Brand.builder().tenantId("shop-a").name("Bata").code("BATA").build());
        Category cat = categoryRepository.save(Category.builder().tenantId("shop-a").name("Formal").code("FRM").build());
        Product product = productRepository.save(Product.builder()
                .tenantId("shop-a")
                .name("Oxford Classic")
                .articleNumber("BAT-OX-01")
                .brand(brand)
                .category(cat)
                .build());
        ProductVariant variant = variantRepository.save(ProductVariant.builder()
                .tenantId("shop-a")
                .product(product)
                .sizeSystem(euSizeSystem)
                .sizeValue("42")
                .color("Black")
                .sku("BAT-OX-BLK-42")
                .sellingPrice(new BigDecimal("70.00"))
                .mrp(new BigDecimal("90.00"))
                .status("ACTIVE")
                .build());

        // Insert inventory directly referencing the variant
        inventoryRepository.save(Inventory.builder()
                .tenantId("shop-a")
                .variant(variant)
                .quantity(5)
                .build());

        // 1. Direct database delete must throw DataIntegrityViolationException due to ON DELETE RESTRICT
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class, () -> {
            variantRepository.delete(variant);
            variantRepository.flush();
        });

        // 2. HTTP endpoint must return HTTP 409 Conflict
        mockMvc.perform(delete("/api/v1/catalog/variants/" + variant.getId())
                        .header("Authorization", "Bearer " + shopAOwnerToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("business records")));

        // Verify variant still exists
        assertThat(variantRepository.findById(variant.getId())).isPresent();
    }
}
