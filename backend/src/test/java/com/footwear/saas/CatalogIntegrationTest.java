package com.footwear.saas;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.catalog.dto.*;
import com.footwear.saas.modules.catalog.entity.Brand;
import com.footwear.saas.modules.catalog.entity.Category;
import com.footwear.saas.modules.catalog.entity.FootwearSizeSystem;
import com.footwear.saas.modules.catalog.entity.Product;
import com.footwear.saas.modules.catalog.entity.ProductVariant;
import com.footwear.saas.modules.catalog.repository.*;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.inventory.repository.StockMovementRepository;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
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
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CatalogIntegrationTest {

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
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private String shopAOwnerToken;
    private String shopBOwnerToken;
    private FootwearSizeSystem euSizeSystem;

    @BeforeEach
    void setUp() {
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

    @Test
    @DisplayName("Brand CRUD and duplicate name/code rejection per tenant")
    void testBrandCrudAndDuplicateRejection() throws Exception {
        CreateBrandRequest request = CreateBrandRequest.builder()
                .name("Nike")
                .code("NIKE")
                .description("Just Do It")
                .website("https://nike.com")
                .build();

        // 1. Create Brand for Shop A
        MvcResult result = mockMvc.perform(post("/api/v1/catalog/brands")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("Nike"))
                .andExpect(jsonPath("$.data.code").value("NIKE"))
                .andReturn();

        BrandDto brandA = objectMapper.readValue(
                objectMapper.readTree(result.getResponse().getContentAsString()).get("data").toString(),
                BrandDto.class
        );

        // 2. Duplicate Brand Name within Shop A should fail
        mockMvc.perform(post("/api/v1/catalog/brands")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());

        // 3. Same Brand Name in Shop B should SUCCEED (Tenant Isolation)
        mockMvc.perform(post("/api/v1/catalog/brands")
                        .header("Authorization", "Bearer " + shopBOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("Nike"));

        // 4. Update Brand in Shop A
        UpdateBrandRequest updateReq = UpdateBrandRequest.builder()
                .name("Nike Inc.")
                .description("Updated Description")
                .build();

        mockMvc.perform(put("/api/v1/catalog/brands/" + brandA.getId())
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Nike Inc."));
    }

    @Test
    @DisplayName("Category and Subcategory hierarchy and tenant isolation")
    void testCategoryHierarchyAndTenantIsolation() throws Exception {
        // 1. Create Root Category "Athletic" for Shop A
        CreateCategoryRequest rootReq = CreateCategoryRequest.builder()
                .name("Athletic")
                .code("ATHLETIC")
                .description("Sports and Performance Shoes")
                .build();

        MvcResult rootResult = mockMvc.perform(post("/api/v1/catalog/categories")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rootReq)))
                .andExpect(status().isCreated())
                .andReturn();

        CategoryDto rootCat = objectMapper.readValue(
                objectMapper.readTree(rootResult.getResponse().getContentAsString()).get("data").toString(),
                CategoryDto.class
        );

        // 2. Create Subcategory "Running" under "Athletic"
        CreateCategoryRequest subReq = CreateCategoryRequest.builder()
                .name("Running")
                .code("RUNNING")
                .parentId(rootCat.getId())
                .build();

        mockMvc.perform(post("/api/v1/catalog/categories")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(subReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.parentName").value("Athletic"));

        // 3. Shop B attempting to use Shop A's category as parent should fail
        CreateCategoryRequest crossCatReq = CreateCategoryRequest.builder()
                .name("Cross Subcategory")
                .code("CROSS")
                .parentId(rootCat.getId())
                .build();

        mockMvc.perform(post("/api/v1/catalog/categories")
                        .header("Authorization", "Bearer " + shopBOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(crossCatReq)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Footwear Size Systems and Size Conversion Matrix query")
    void testFootwearSizeSystemsAndConversions() throws Exception {
        // 1. List Size Systems
        mockMvc.perform(get("/api/v1/catalog/sizes/systems")
                        .header("Authorization", "Bearer " + shopAOwnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data[?(@.code == 'EU')]").exists())
                .andExpect(jsonPath("$.data[?(@.code == 'UK')]").exists())
                .andExpect(jsonPath("$.data[?(@.code == 'US_MENS')]").exists())
                .andExpect(jsonPath("$.data[?(@.code == 'CM')]").exists());

        // 2. Get Sizes for EU system
        mockMvc.perform(get("/api/v1/catalog/sizes?systemCode=EU")
                        .header("Authorization", "Bearer " + shopAOwnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.sizeValue == '42')]").exists());

        // 3. Query Size Conversion Matrix for EU 42
        mockMvc.perform(get("/api/v1/catalog/sizes/conversions?fromSystem=EU&sizeValue=42")
                        .header("Authorization", "Bearer " + shopAOwnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.toSystemCode == 'UK' && @.toSizeValue == '7.5')]").exists())
                .andExpect(jsonPath("$.data[?(@.toSystemCode == 'US_MENS' && @.toSizeValue == '8.5')]").exists());
    }

    @Test
    @DisplayName("Product CRUD, Article uniqueness, and dynamic search")
    void testProductCrudAndSearch() throws Exception {
        // Create Brand and Category first
        Brand brand = brandRepository.save(Brand.builder()
                .tenantId("shop-a")
                .name("Adidas")
                .code("ADIDAS")
                .isActive(true)
                .build());

        Category category = categoryRepository.save(Category.builder()
                .tenantId("shop-a")
                .name("Sneakers")
                .code("SNEAKERS")
                .isActive(true)
                .build());

        CreateProductRequest productReq = CreateProductRequest.builder()
                .name("Ultraboost Light")
                .articleNumber("UB-LT-2026")
                .brandId(brand.getId())
                .categoryId(category.getId())
                .gender("MEN")
                .description("Lightweight responsive running shoe")
                .status("ACTIVE")
                .build();

        // 1. Create Product
        MvcResult result = mockMvc.perform(post("/api/v1/catalog/products")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(productReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("Ultraboost Light"))
                .andExpect(jsonPath("$.data.articleNumber").value("UB-LT-2026"))
                .andReturn();

        ProductDto product = objectMapper.readValue(
                objectMapper.readTree(result.getResponse().getContentAsString()).get("data").toString(),
                ProductDto.class
        );

        // 2. Duplicate Article Number within Shop A rejected
        mockMvc.perform(post("/api/v1/catalog/products")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(productReq)))
                .andExpect(status().isBadRequest());

        // 3. Search Products by keyword
        mockMvc.perform(get("/api/v1/catalog/products?keyword=Ultraboost")
                        .header("Authorization", "Bearer " + shopAOwnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].articleNumber").value("UB-LT-2026"));

        // 4. Shop B search should find 0 results (Tenant Isolation)
        mockMvc.perform(get("/api/v1/catalog/products?keyword=Ultraboost")
                        .header("Authorization", "Bearer " + shopBOwnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isEmpty());
    }

    @Test
    @DisplayName("Product Variants: Price validation, duplicate SKU/barcode, and duplicate size/color rejection")
    void testProductVariantsAndValidation() throws Exception {
        Brand brand = brandRepository.save(Brand.builder()
                .tenantId("shop-a")
                .name("Puma")
                .code("PUMA")
                .build());

        Category category = categoryRepository.save(Category.builder()
                .tenantId("shop-a")
                .name("Casual")
                .code("CASUAL")
                .build());

        Product product = productRepository.save(Product.builder()
                .tenantId("shop-a")
                .name("Suede Classic")
                .articleNumber("PUM-SUE-01")
                .brand(brand)
                .category(category)
                .gender("UNISEX")
                .build());

        // 1. Invalid Price: MRP less than Selling Price should fail
        CreateVariantRequest invalidPriceReq = CreateVariantRequest.builder()
                .sizeSystemId(euSizeSystem.getId())
                .sizeValue("42")
                .color("Navy Blue")
                .sku("PUM-SUE-BLU-42")
                .sellingPrice(new BigDecimal("100.00"))
                .mrp(new BigDecimal("80.00")) // MRP < Selling Price
                .build();

        mockMvc.perform(post("/api/v1/catalog/variants/products/" + product.getId())
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidPriceReq)))
                .andExpect(status().isBadRequest());

        // 2. Valid Variant creation
        CreateVariantRequest validVariantReq = CreateVariantRequest.builder()
                .sizeSystemId(euSizeSystem.getId())
                .sizeValue("42")
                .color("Navy Blue")
                .sku("PUM-SUE-BLU-42")
                .barcode("8901234567890")
                .sellingPrice(new BigDecimal("75.00"))
                .mrp(new BigDecimal("90.00"))
                .build();

        mockMvc.perform(post("/api/v1/catalog/variants/products/" + product.getId())
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validVariantReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.sku").value("PUM-SUE-BLU-42"))
                .andExpect(jsonPath("$.data.barcode").value("8901234567890"));

        // 3. Duplicate Size and Color on the same product rejected
        CreateVariantRequest duplicateSizeColorReq = CreateVariantRequest.builder()
                .sizeSystemId(euSizeSystem.getId())
                .sizeValue("42")
                .color("Navy Blue")
                .sku("PUM-SUE-BLU-42-DIFF")
                .sellingPrice(new BigDecimal("75.00"))
                .mrp(new BigDecimal("90.00"))
                .build();

        mockMvc.perform(post("/api/v1/catalog/variants/products/" + product.getId())
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicateSizeColorReq)))
                .andExpect(status().isBadRequest());

        // 4. Duplicate SKU rejection
        CreateVariantRequest duplicateSkuReq = CreateVariantRequest.builder()
                .sizeSystemId(euSizeSystem.getId())
                .sizeValue("43")
                .color("Navy Blue")
                .sku("PUM-SUE-BLU-42") // Duplicate SKU
                .sellingPrice(new BigDecimal("75.00"))
                .mrp(new BigDecimal("90.00"))
                .build();

        mockMvc.perform(post("/api/v1/catalog/variants/products/" + product.getId())
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicateSkuReq)))
                .andExpect(status().isConflict());

        // 5. Duplicate Barcode rejection
        CreateVariantRequest duplicateBarcodeReq = CreateVariantRequest.builder()
                .sizeSystemId(euSizeSystem.getId())
                .sizeValue("44")
                .color("Navy Blue")
                .sku("PUM-SUE-BLU-44")
                .barcode("8901234567890") // Duplicate Barcode
                .sellingPrice(new BigDecimal("75.00"))
                .mrp(new BigDecimal("90.00"))
                .build();

        mockMvc.perform(post("/api/v1/catalog/variants/products/" + product.getId())
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicateBarcodeReq)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Fast Barcode & SKU lookup for POS/Scanners")
    void testSkuAndBarcodeLookup() throws Exception {
        Brand brand = brandRepository.save(Brand.builder()
                .tenantId("shop-a")
                .name("Reebok")
                .code("REEBOK")
                .build());

        Category category = categoryRepository.save(Category.builder()
                .tenantId("shop-a")
                .name("Gym")
                .code("GYM")
                .build());

        Product product = productRepository.save(Product.builder()
                .tenantId("shop-a")
                .name("Nano X3")
                .articleNumber("RBK-NANO-X3")
                .brand(brand)
                .category(category)
                .build());

        variantRepository.save(ProductVariant.builder()
                .tenantId("shop-a")
                .product(product)
                .sizeSystem(euSizeSystem)
                .sizeValue("41")
                .color("Core Black")
                .sku("RBK-NX3-BLK-41")
                .barcode("778899001122")
                .sellingPrice(new BigDecimal("120.00"))
                .mrp(new BigDecimal("130.00"))
                .status("ACTIVE")
                .build());

        // 1. Lookup by Barcode
        mockMvc.perform(get("/api/v1/catalog/variants/lookup?barcode=778899001122")
                        .header("Authorization", "Bearer " + shopAOwnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.productName").value("Nano X3"))
                .andExpect(jsonPath("$.data.sku").value("RBK-NX3-BLK-41"));

        // 2. Lookup by SKU
        mockMvc.perform(get("/api/v1/catalog/variants/lookup?sku=RBK-NX3-BLK-41")
                        .header("Authorization", "Bearer " + shopAOwnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.productName").value("Nano X3"))
                .andExpect(jsonPath("$.data.barcode").value("778899001122"));

        // 3. Shop B lookup of Shop A's barcode should fail (cross-tenant protection)
        mockMvc.perform(get("/api/v1/catalog/variants/lookup?barcode=778899001122")
                        .header("Authorization", "Bearer " + shopBOwnerToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Cross-tenant protection: Shop B cannot mutate Shop A products or variants")
    void testCrossTenantMutationBlocked() throws Exception {
        Brand brandA = brandRepository.save(Brand.builder()
                .tenantId("shop-a")
                .name("Converse")
                .code("CONVERSE")
                .build());

        Category catA = categoryRepository.save(Category.builder()
                .tenantId("shop-a")
                .name("Chuck")
                .code("CHUCK")
                .build());

        Product productA = productRepository.save(Product.builder()
                .tenantId("shop-a")
                .name("Chuck Taylor All Star")
                .articleNumber("CNV-CT-70")
                .brand(brandA)
                .category(catA)
                .build());

        // Shop B attempting to delete Shop A's product should fail
        mockMvc.perform(delete("/api/v1/catalog/products/" + productA.getId())
                        .header("Authorization", "Bearer " + shopBOwnerToken))
                .andExpect(status().isBadRequest());

        // Verify product still exists in database
        assertThat(productRepository.findById(productA.getId())).isPresent();
    }
}

