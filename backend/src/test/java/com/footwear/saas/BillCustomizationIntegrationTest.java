package com.footwear.saas;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.billing.dto.UpdateBillCustomizationRequest;
import com.footwear.saas.modules.billing.entity.BillCustomization;
import com.footwear.saas.modules.billing.repository.BillCustomizationRepository;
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
import com.footwear.saas.modules.pos.repository.InvoiceDeliveryLogRepository;
import com.footwear.saas.modules.pos.repository.SaleItemRepository;
import com.footwear.saas.modules.pos.repository.SalePaymentRepository;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.pos.repository.SaleSequenceRepository;
import com.footwear.saas.modules.returns.repository.ExchangeItemRepository;
import com.footwear.saas.modules.returns.repository.ProductReturnRepository;
import com.footwear.saas.modules.returns.repository.ReturnItemRepository;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class BillCustomizationIntegrationTest {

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
    private BillCustomizationRepository customizationRepository;

    @Autowired
    private ProductVariantRepository productVariantRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private BrandRepository brandRepository;

    @Autowired
    private CategoryRepository categoryRepository;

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
    private InvoiceDeliveryLogRepository invoiceDeliveryLogRepository;

    @Autowired
    private ProductReturnRepository productReturnRepository;

    @Autowired
    private ReturnItemRepository returnItemRepository;

    @Autowired
    private ExchangeItemRepository exchangeItemRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private com.footwear.saas.modules.tenant.repository.TenantSettingsRepository tenantSettingsRepository;

    private String shopAOwnerToken;
    private String shopAStaffToken;
    private String shopBOwnerToken;
    private ProductVariant variantA;

    @BeforeEach
    void setUp() {
        tearDown();

        // 1. Tenants
        Tenant shopA = tenantRepository.findById("shop-a").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("shop-a")
                        .name("Shop A Shoes")
                        .subdomain("shop-a")
                        .status("ACTIVE")
                        .currency("INR")
                        .build()));

        Tenant shopB = tenantRepository.findById("shop-b").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("shop-b")
                        .name("Shop B Footwear")
                        .subdomain("shop-b")
                        .status("ACTIVE")
                        .currency("INR")
                        .build()));

        // 2. Roles & Users
        Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER").orElseThrow();
        Role staffRole = roleRepository.findByName("ROLE_STAFF").orElseThrow();

        User ownerA = userRepository.save(User.builder()
                .tenantId("shop-a")
                .username("owner_a_bill")
                .email("owner_a_bill@test.com")
                .firstName("A-Owner")
                .lastName("Shop")
                .passwordHash(passwordEncoder.encode("Secret123!"))
                .roles(Set.of(ownerRole))
                .isActive(true)
                .build());

        User staffA = userRepository.save(User.builder()
                .tenantId("shop-a")
                .username("staff_a_bill")
                .email("staff_a_bill@test.com")
                .firstName("A-Staff")
                .lastName("Shop")
                .passwordHash(passwordEncoder.encode("Secret123!"))
                .roles(Set.of(staffRole))
                .isActive(true)
                .build());

        User ownerB = userRepository.save(User.builder()
                .tenantId("shop-b")
                .username("owner_b_bill")
                .email("owner_b_bill@test.com")
                .firstName("B-Owner")
                .lastName("Shop")
                .passwordHash(passwordEncoder.encode("Secret123!"))
                .roles(Set.of(ownerRole))
                .isActive(true)
                .build());

        shopAOwnerToken = jwtTokenProvider.generateAccessToken(ownerA);
        shopAStaffToken = jwtTokenProvider.generateAccessToken(staffA);
        shopBOwnerToken = jwtTokenProvider.generateAccessToken(ownerB);

        // 3. Catalog setup for checkout tests
        FootwearSizeSystem ukSystem = sizeSystemRepository.findByCodeIgnoreCase("UK").orElseGet(() ->
                sizeSystemRepository.save(FootwearSizeSystem.builder().code("UK").name("UK Size").region("UK").build())
        );

        Brand puma = brandRepository.save(Brand.builder().tenantId("shop-a").name("Puma").code("PUMA").build());
        Category casual = categoryRepository.save(Category.builder().tenantId("shop-a").name("Casual").code("CAS").build());

        Product sneaker = productRepository.save(Product.builder()
                .tenantId("shop-a")
                .brand(puma)
                .category(casual)
                .name("Smash v2 Sneaker")
                .articleNumber("PUM-SMASH-01")
                .gender("UNISEX")
                .status("ACTIVE")
                .build());

        variantA = productVariantRepository.save(ProductVariant.builder()
                .tenantId("shop-a")
                .product(sneaker)
                .sizeSystem(ukSystem)
                .sizeValue("8")
                .color("White")
                .sku("PUM-WH-08")
                .sellingPrice(new BigDecimal("1500.00"))
                .mrp(new BigDecimal("1999.00"))
                .status("ACTIVE")
                .build());

        inventoryRepository.save(Inventory.builder()
                .tenantId("shop-a")
                .variant(variantA)
                .quantity(50)
                .lowStockThreshold(5)
                .build());
    }

    @AfterEach
    void tearDown() {
        tenantSettingsRepository.deleteById("shop-a");
        tenantSettingsRepository.deleteById("shop-b");
        exchangeItemRepository.deleteAll();
        returnItemRepository.deleteAll();
        productReturnRepository.deleteAll();
        invoiceDeliveryLogRepository.deleteAll();
        salePaymentRepository.deleteAll();
        saleItemRepository.deleteAll();
        saleRepository.deleteAll();
        saleSequenceRepository.deleteAll();
        stockMovementRepository.deleteAll();
        inventoryRepository.deleteAll();
        productVariantRepository.deleteAll();
        productRepository.deleteAll();
        brandRepository.deleteAll();
        categoryRepository.deleteAll();
        customizationRepository.deleteAll();
        userRepository.findByUsername("owner_a_bill").ifPresent(userRepository::delete);
        userRepository.findByUsername("staff_a_bill").ifPresent(userRepository::delete);
        userRepository.findByUsername("owner_b_bill").ifPresent(userRepository::delete);
    }

    @Test
    @DisplayName("Should retrieve default bill customization if not configured yet")
    void testGetDefaultCustomization() throws Exception {
        mockMvc.perform(get("/api/v1/billing/customization")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .header("X-Tenant-ID", "shop-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.tenantId").value("shop-a"))
                .andExpect(jsonPath("$.data.primaryColor").value("#4F46E5"))
                .andExpect(jsonPath("$.data.fontStyle").value("MODERN"))
                .andExpect(jsonPath("$.data.defaultPaperSize").value("80MM"))
                .andExpect(jsonPath("$.data.showBrand").value(true))
                .andExpect(jsonPath("$.data.showSize").value(true));
    }

    @Test
    @DisplayName("Should update bill customization with custom styling and field visibility")
    void testUpdateCustomization() throws Exception {
        UpdateBillCustomizationRequest updateReq = UpdateBillCustomizationRequest.builder()
                .templateName("Grand Festive Template")
                .primaryColor("#059669") // Emerald
                .fontStyle("CLASSIC")
                .fontSize("LARGE")
                .logoPosition("LEFT")
                .logoSize("LARGE")
                .showSku(false)
                .showBrand(true)
                .headerMessage("दिवाळी धमाका ऑफर / Diwali Dhamaka Offer")
                .thankYouMessage("पुन्हा भेट द्या! / Visit again!")
                .returnPolicyText("माल बदलून मिळण्याची मुदत १० दिवस. / Exchange within 10 days.")
                .qrPosition("BOTTOM_CENTER")
                .defaultPaperSize("58MM")
                .build();

        mockMvc.perform(put("/api/v1/billing/customization")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.templateName").value("Grand Festive Template"))
                .andExpect(jsonPath("$.data.primaryColor").value("#059669"))
                .andExpect(jsonPath("$.data.fontStyle").value("CLASSIC"))
                .andExpect(jsonPath("$.data.fontSize").value("LARGE"))
                .andExpect(jsonPath("$.data.logoPosition").value("LEFT"))
                .andExpect(jsonPath("$.data.showSku").value(false))
                .andExpect(jsonPath("$.data.defaultPaperSize").value("58MM"))
                .andExpect(jsonPath("$.data.qrPosition").value("BOTTOM_CENTER"));
    }

    @Test
    @DisplayName("Should reset bill customization to default settings")
    void testResetToDefault() throws Exception {
        // First modify existing
        BillCustomization custom = customizationRepository.findByTenantId("shop-a")
                .orElseGet(() -> BillCustomization.builder().tenantId("shop-a").build());
        custom.setTemplateName("Temp Customized");
        custom.setPrimaryColor("#DC2626");
        custom.setShowBrand(false);
        custom.setDefaultPaperSize("58MM");
        customizationRepository.save(custom);

        mockMvc.perform(post("/api/v1/billing/customization/reset")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .header("X-Tenant-ID", "shop-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.primaryColor").value("#4F46E5"))
                .andExpect(jsonPath("$.data.showBrand").value(true))
                .andExpect(jsonPath("$.data.defaultPaperSize").value("80MM"));
    }

    @Test
    @DisplayName("Should upload valid logo image and store base64 data URI safely")
    void testUploadValidLogo() throws Exception {
        // Create 100x50 valid PNG in memory
        BufferedImage img = new BufferedImage(100, 50, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", baos);
        byte[] pngBytes = baos.toByteArray();

        MockMultipartFile file = new MockMultipartFile(
                "file", "logo.png", "image/png", pngBytes
        );

        mockMvc.perform(multipart("/api/v1/billing/customization/logo")
                        .file(file)
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .header("X-Tenant-ID", "shop-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.contentType").value("image/png"))
                .andExpect(jsonPath("$.data.logoUrl").value(org.hamcrest.Matchers.startsWith("data:image/png;base64,")));
    }

    @Test
    @DisplayName("Should reject invalid or unsupported logo upload")
    void testUploadInvalidLogo() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "malicious.txt", "text/plain", "Not an image file content".getBytes()
        );

        mockMvc.perform(multipart("/api/v1/billing/customization/logo")
                        .file(file)
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .header("X-Tenant-ID", "shop-a"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Should generate sample PDF preview successfully")
    void testGenerateSamplePdf() throws Exception {
        UpdateBillCustomizationRequest req = UpdateBillCustomizationRequest.builder()
                .primaryColor("#2563EB")
                .headerMessage("Sample Preview Test")
                .build();

        MvcResult result = mockMvc.perform(post("/api/v1/billing/customization/sample-pdf")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn();

        byte[] pdfBytes = result.getResponse().getContentAsByteArray();
        assertThat(pdfBytes).isNotEmpty();
        assertThat(new String(pdfBytes, 0, 5)).isEqualTo("%PDF-");
    }

    @Test
    @DisplayName("Historical snapshot preservation: Sale keeps template snapshot from time of checkout")
    void testHistoricalTemplateSnapshotPreservation() throws Exception {
        // Step 1: Set Customization 1 (Blue #2563EB)
        BillCustomization custom = customizationRepository.findByTenantId("shop-a")
                .orElseGet(() -> BillCustomization.builder().tenantId("shop-a").build());
        custom.setTemplateName("Template-Blue");
        custom.setPrimaryColor("#2563EB");
        custom.setDefaultPaperSize("80MM");
        customizationRepository.save(custom);

        // Step 2: Make Sale 1
        CheckoutRequest checkout1 = CheckoutRequest.builder()
                .items(List.of(CartItemRequest.builder().variantId(variantA.getId()).quantity(1).build()))
                .payments(List.of(PaymentRequest.builder().paymentMethod("CASH").amount(new BigDecimal("1500.00")).build()))
                .build();

        MvcResult res1 = mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(checkout1)))
                .andExpect(status().isCreated())
                .andReturn();

        Sale sale1 = saleRepository.findAll().get(0);
        assertThat(sale1.getTemplateSnapshot()).isNotNull();
        assertThat(sale1.getTemplateSnapshot()).contains("Template-Blue");
        assertThat(sale1.getTemplateSnapshot()).contains("#2563EB");

        // Step 3: Now Shop Owner modifies customization to Emerald (#059669)
        UpdateBillCustomizationRequest updateReq = UpdateBillCustomizationRequest.builder()
                .templateName("Template-Emerald")
                .primaryColor("#059669")
                .build();

        mockMvc.perform(put("/api/v1/billing/customization")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk());

        // Step 4: Fetch Sale 1 receipt: must STILL return Template-Blue (#2563EB) from snapshot!
        mockMvc.perform(get("/api/v1/pos/sales/" + sale1.getId() + "/receipt")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.customization.templateName").value("Template-Blue"))
                .andExpect(jsonPath("$.data.customization.primaryColor").value("#2563EB"));

        // Step 5: Public invoice view for Sale 1 must also preserve historical Template-Blue!
        mockMvc.perform(get("/api/v1/public/invoices/" + sale1.getPublicAccessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.customization.templateName").value("Template-Blue"))
                .andExpect(jsonPath("$.data.customization.primaryColor").value("#2563EB"));
    }

    @Test
    @DisplayName("Tenant isolation: Shop Owner cannot view or alter another tenant's bill customization")
    void testTenantIsolation() throws Exception {
        // Shop B attempts to access with header for shop-a
        mockMvc.perform(get("/api/v1/billing/customization")
                        .header("Authorization", "Bearer " + shopBOwnerToken)
                        .header("X-Tenant-ID", "shop-a"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Staff member can view customization for POS billing but is forbidden from modifying it")
    void testStaffPermissions() throws Exception {
        // Staff CAN view
        mockMvc.perform(get("/api/v1/billing/customization")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a"))
                .andExpect(status().isOk());

        // Staff CANNOT modify
        UpdateBillCustomizationRequest updateReq = UpdateBillCustomizationRequest.builder()
                .primaryColor("#111827")
                .build();

        mockMvc.perform(put("/api/v1/billing/customization")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isForbidden());

        // Staff CANNOT reset
        mockMvc.perform(post("/api/v1/billing/customization/reset")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .header("X-Tenant-ID", "shop-a"))
                .andExpect(status().isForbidden());
    }
}
