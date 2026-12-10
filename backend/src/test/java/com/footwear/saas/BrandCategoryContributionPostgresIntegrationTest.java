package com.footwear.saas;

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
import com.footwear.saas.modules.pos.entity.Sale;
import com.footwear.saas.modules.pos.entity.SaleItem;
import com.footwear.saas.modules.pos.repository.SaleItemRepository;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.reports.repository.projection.ArticleContributionProjection;
import com.footwear.saas.modules.reports.repository.projection.BrandContributionProjection;
import com.footwear.saas.modules.reports.repository.projection.BrandExchangeProjection;
import com.footwear.saas.modules.reports.repository.projection.BrandReturnProjection;
import com.footwear.saas.modules.reports.repository.projection.CategoryContributionProjection;
import com.footwear.saas.modules.reports.repository.projection.CategoryExchangeProjection;
import com.footwear.saas.modules.reports.dto.BrandCategoryContributionDto;
import com.footwear.saas.modules.reports.dto.BrandContributionDto;
import com.footwear.saas.modules.reports.dto.CategoryContributionDto;
import com.footwear.saas.modules.reports.service.ReportsAnalyticsService;
import com.footwear.saas.modules.returns.entity.ExchangeItem;
import com.footwear.saas.modules.returns.entity.ProductReturn;
import com.footwear.saas.modules.returns.entity.ReturnItem;
import com.footwear.saas.modules.returns.repository.ExchangeItemRepository;
import com.footwear.saas.modules.returns.repository.ProductReturnRepository;
import com.footwear.saas.modules.returns.repository.ReturnItemRepository;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class BrandCategoryContributionPostgresIntegrationTest {

    @Autowired
    private SaleItemRepository saleItemRepository;

    @Autowired
    private SaleRepository saleRepository;

    @Autowired
    private ReturnItemRepository returnItemRepository;

    @Autowired
    private ExchangeItemRepository exchangeItemRepository;

    @Autowired
    private ProductReturnRepository productReturnRepository;

    @Autowired
    private ReportsAnalyticsService reportsAnalyticsService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ProductVariantRepository productVariantRepository;

    @Autowired
    private BrandRepository brandRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private FootwearSizeSystemRepository sizeSystemRepository;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EntityManager entityManager;

    private Tenant tenant1;
    private Tenant tenant2;
    private Brand brandNike;
    private Brand brandPuma;
    private Category catSneakers;
    private Category catFormal;
    private FootwearSizeSystem sizeSystem;
    private User testUser;

    @BeforeEach
    void setUp() {
        tenant1 = tenantRepository.findById("pg-contrib-tenant-1").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("pg-contrib-tenant-1")
                        .name("PG Contrib Tenant 1")
                        .subdomain("contrib-1")
                        .status("ACTIVE")
                        .currency("INR")
                        .build()));

        tenant2 = tenantRepository.findById("pg-contrib-tenant-2").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("pg-contrib-tenant-2")
                        .name("PG Contrib Tenant 2")
                        .subdomain("contrib-2")
                        .status("ACTIVE")
                        .currency("INR")
                        .build()));

        testUser = userRepository.save(User.builder()
                .tenantId("pg-contrib-tenant-1")
                .username("user_contrib_" + UUID.randomUUID().toString().substring(0, 8))
                .email("contrib_" + UUID.randomUUID().toString().substring(0, 8) + "@test.com")
                .firstName("Test")
                .lastName("Contrib")
                .passwordHash("hash")
                .isActive(true)
                .build());

        sizeSystem = sizeSystemRepository.findAll().stream().findFirst().orElseGet(() ->
                sizeSystemRepository.save(FootwearSizeSystem.builder()
                        .code("EU")
                        .name("European")
                        .region("Europe")
                        .build()));

        brandNike = brandRepository.save(Brand.builder()
                .tenantId("pg-contrib-tenant-1")
                .name("Nike")
                .code("NIKE_" + UUID.randomUUID().toString().substring(0, 6))
                .build());

        brandPuma = brandRepository.save(Brand.builder()
                .tenantId("pg-contrib-tenant-1")
                .name("Puma")
                .code("PUMA_" + UUID.randomUUID().toString().substring(0, 6))
                .build());

        catSneakers = categoryRepository.save(Category.builder()
                .tenantId("pg-contrib-tenant-1")
                .name("Sneakers")
                .code("SNK_" + UUID.randomUUID().toString().substring(0, 6))
                .build());

        catFormal = categoryRepository.save(Category.builder()
                .tenantId("pg-contrib-tenant-1")
                .name("Formal")
                .code("FRM_" + UUID.randomUUID().toString().substring(0, 6))
                .build());
    }

    @Test
    @DisplayName("PostgreSQL Integration: Brand & Category Contribution queries execute and aggregate accurately")
    void testBrandCategoryContribution_PostgresExecution() {
        // 1. Create Products
        // Product A: Nike Sneaker
        Product pNike = productRepository.save(Product.builder()
                .tenantId("pg-contrib-tenant-1")
                .name("Nike Air Force 1")
                .articleNumber("ART-NIKE-01")
                .brand(brandNike)
                .category(catSneakers)
                .gender("UNISEX")
                .build());

        ProductVariant vNike = productVariantRepository.save(ProductVariant.builder()
                .tenantId("pg-contrib-tenant-1")
                .product(pNike)
                .sizeSystem(sizeSystem)
                .sizeValue("42")
                .color("White")
                .sku("SKU-NK-42")
                .sellingPrice(new BigDecimal("5000.00"))
                .mrp(new BigDecimal("6000.00"))
                .build());

        // Product B: Puma Sneaker
        Product pPuma = productRepository.save(Product.builder()
                .tenantId("pg-contrib-tenant-1")
                .name("Puma Suede Classic")
                .articleNumber("ART-PUMA-01")
                .brand(brandPuma)
                .category(catSneakers)
                .gender("UNISEX")
                .build());

        ProductVariant vPuma = productVariantRepository.save(ProductVariant.builder()
                .tenantId("pg-contrib-tenant-1")
                .product(pPuma)
                .sizeSystem(sizeSystem)
                .sizeValue("41")
                .color("Black")
                .sku("SKU-PM-41")
                .sellingPrice(new BigDecimal("3000.00"))
                .mrp(new BigDecimal("3500.00"))
                .build());

        // Product C: Unbranded & General
        Brand brandGeneric = brandRepository.save(Brand.builder()
                .tenantId("pg-contrib-tenant-1")
                .name("Unbranded")
                .code("UNB_" + UUID.randomUUID().toString().substring(0, 6))
                .build());

        Category catGeneral = categoryRepository.save(Category.builder()
                .tenantId("pg-contrib-tenant-1")
                .name("General")
                .code("GEN_" + UUID.randomUUID().toString().substring(0, 6))
                .build());

        Product pUnbranded = productRepository.save(Product.builder()
                .tenantId("pg-contrib-tenant-1")
                .name("Local Leather Loafer")
                .articleNumber("ART-LOC-01")
                .brand(brandGeneric)
                .category(catGeneral)
                .gender("MEN")
                .build());

        ProductVariant vUnbranded = productVariantRepository.save(ProductVariant.builder()
                .tenantId("pg-contrib-tenant-1")
                .product(pUnbranded)
                .sizeSystem(sizeSystem)
                .sizeValue("43")
                .color("Brown")
                .sku("SKU-LOC-43")
                .sellingPrice(new BigDecimal("1500.00"))
                .mrp(new BigDecimal("2000.00"))
                .build());

        // 2. Create Completed Sale in Tenant 1
        Sale sale1 = saleRepository.save(Sale.builder()
                .tenantId("pg-contrib-tenant-1")
                .saleNumber("SALE-PG-C1-" + UUID.randomUUID().toString().substring(0, 6))
                .publicAccessToken(UUID.randomUUID().toString())
                .salesperson(testUser)
                .salespersonName("Test Contrib")
                .subtotal(new BigDecimal("14500.00"))
                .taxRate(BigDecimal.ZERO)
                .taxAmount(BigDecimal.ZERO)
                .discountPercentage(BigDecimal.ZERO)
                .discountAmount(new BigDecimal("500.00"))
                .grandTotal(new BigDecimal("14000.00"))
                .paidAmount(new BigDecimal("14000.00"))
                .paymentStatus("COMPLETED")
                .build());

        // Item 1: 2 pairs of Nike @ 5,000, discount 500, net 9,500
        SaleItem item1 = saleItemRepository.save(SaleItem.builder()
                .sale(sale1)
                .tenantId("pg-contrib-tenant-1")
                .variant(vNike)
                .productName(pNike.getName())
                .articleNumber(pNike.getArticleNumber())
                .brandName("Nike")
                .sizeSystem("EU")
                .sizeValue("42")
                .color("White")
                .sku(vNike.getSku())
                .unitPrice(new BigDecimal("5000.00"))
                .mrp(new BigDecimal("6000.00"))
                .quantity(2)
                .discountAmount(new BigDecimal("500.00"))
                .itemTotal(new BigDecimal("9500.00"))
                .build());

        // Item 2: 1 pair of Puma @ 3,000, discount 0, net 3,000
        SaleItem item2 = saleItemRepository.save(SaleItem.builder()
                .sale(sale1)
                .tenantId("pg-contrib-tenant-1")
                .variant(vPuma)
                .productName(pPuma.getName())
                .articleNumber(pPuma.getArticleNumber())
                .brandName("Puma")
                .sizeSystem("EU")
                .sizeValue("41")
                .color("Black")
                .sku(vPuma.getSku())
                .unitPrice(new BigDecimal("3000.00"))
                .mrp(new BigDecimal("3500.00"))
                .quantity(1)
                .discountAmount(BigDecimal.ZERO)
                .itemTotal(new BigDecimal("3000.00"))
                .build());

        // Item 3: 1 pair of Unbranded @ 1,500, discount 0, net 1,500
        SaleItem item3 = saleItemRepository.save(SaleItem.builder()
                .sale(sale1)
                .tenantId("pg-contrib-tenant-1")
                .variant(vUnbranded)
                .productName(pUnbranded.getName())
                .articleNumber(pUnbranded.getArticleNumber())
                .brandName(null)
                .sizeSystem("EU")
                .sizeValue("43")
                .color("Brown")
                .sku(vUnbranded.getSku())
                .unitPrice(new BigDecimal("1500.00"))
                .mrp(new BigDecimal("2000.00"))
                .quantity(1)
                .discountAmount(BigDecimal.ZERO)
                .itemTotal(new BigDecimal("1500.00"))
                .build());

        // 3. Create Cancelled Sale in Tenant 1 (must be excluded)
        Sale saleCancelled = saleRepository.save(Sale.builder()
                .tenantId("pg-contrib-tenant-1")
                .saleNumber("SALE-PG-CANC-" + UUID.randomUUID().toString().substring(0, 6))
                .publicAccessToken(UUID.randomUUID().toString())
                .salesperson(testUser)
                .salespersonName("Test Contrib")
                .subtotal(new BigDecimal("5000.00"))
                .taxRate(BigDecimal.ZERO)
                .taxAmount(BigDecimal.ZERO)
                .discountPercentage(BigDecimal.ZERO)
                .discountAmount(BigDecimal.ZERO)
                .grandTotal(new BigDecimal("5000.00"))
                .paidAmount(BigDecimal.ZERO)
                .paymentStatus("CANCELLED")
                .build());

        saleItemRepository.save(SaleItem.builder()
                .sale(saleCancelled)
                .tenantId("pg-contrib-tenant-1")
                .variant(vNike)
                .productName(pNike.getName())
                .articleNumber(pNike.getArticleNumber())
                .brandName("Nike")
                .sizeSystem("EU")
                .sizeValue("42")
                .color("White")
                .sku(vNike.getSku())
                .unitPrice(new BigDecimal("5000.00"))
                .mrp(new BigDecimal("6000.00"))
                .quantity(1)
                .discountAmount(BigDecimal.ZERO)
                .itemTotal(new BigDecimal("5000.00"))
                .build());

        // 4. Create Return in Tenant 1 (1 pair of Nike returned, refund 5000)
        ProductReturn pr = productReturnRepository.save(ProductReturn.builder()
                .tenantId("pg-contrib-tenant-1")
                .returnNumber("RET-PG-C1-" + UUID.randomUUID().toString().substring(0, 6))
                .returnType("RETURN")
                .sale(sale1)
                .originalSaleNumber(sale1.getSaleNumber())
                .processedBy(testUser)
                .processedByName("Test User")
                .totalReturnAmount(new BigDecimal("4750.00"))
                .netRefundAmount(new BigDecimal("4750.00"))
                .refundPaymentMethod("CASH")
                .reason("Size mismatch")
                .build());

        returnItemRepository.save(ReturnItem.builder()
                .productReturn(pr)
                .tenantId("pg-contrib-tenant-1")
                .saleItem(item1)
                .returnedVariant(vNike)
                .productName(pNike.getName())
                .articleNumber(pNike.getArticleNumber())
                .brandName("Nike")
                .sizeSystem("EU")
                .sizeValue("42")
                .color("White")
                .sku(vNike.getSku())
                .quantity(1)
                .unitPrice(new BigDecimal("5000.00"))
                .totalRefundAmount(new BigDecimal("4750.00"))
                .itemCondition("RESALABLE")
                .build());

        // 5. Create Sale in Tenant 2 (must be excluded due to tenant isolation)
        Brand brandT2 = brandRepository.save(Brand.builder()
                .tenantId("pg-contrib-tenant-2")
                .name("Nike")
                .code("NIKE_T2_" + UUID.randomUUID().toString().substring(0, 6))
                .build());

        Category catT2 = categoryRepository.save(Category.builder()
                .tenantId("pg-contrib-tenant-2")
                .name("Sneakers")
                .code("SNK_T2_" + UUID.randomUUID().toString().substring(0, 6))
                .build());

        Product pT2 = productRepository.save(Product.builder()
                .tenantId("pg-contrib-tenant-2")
                .name("Nike Air Force 1 T2")
                .articleNumber("ART-NIKE-T2")
                .brand(brandT2)
                .category(catT2)
                .gender("UNISEX")
                .build());

        ProductVariant vT2 = productVariantRepository.save(ProductVariant.builder()
                .tenantId("pg-contrib-tenant-2")
                .product(pT2)
                .sizeSystem(sizeSystem)
                .sizeValue("42")
                .color("White")
                .sku("SKU-NK-T2")
                .sellingPrice(new BigDecimal("5000.00"))
                .mrp(new BigDecimal("6000.00"))
                .build());

        Sale saleTenant2 = saleRepository.save(Sale.builder()
                .tenantId("pg-contrib-tenant-2")
                .saleNumber("SALE-PG-T2-" + UUID.randomUUID().toString().substring(0, 6))
                .publicAccessToken(UUID.randomUUID().toString())
                .salesperson(testUser)
                .salespersonName("Test Contrib")
                .subtotal(new BigDecimal("5000.00"))
                .taxRate(BigDecimal.ZERO)
                .taxAmount(BigDecimal.ZERO)
                .discountPercentage(BigDecimal.ZERO)
                .discountAmount(BigDecimal.ZERO)
                .grandTotal(new BigDecimal("5000.00"))
                .paidAmount(new BigDecimal("5000.00"))
                .paymentStatus("COMPLETED")
                .build());

        saleItemRepository.save(SaleItem.builder()
                .sale(saleTenant2)
                .tenantId("pg-contrib-tenant-2")
                .variant(vT2)
                .productName(pT2.getName())
                .articleNumber(pT2.getArticleNumber())
                .brandName("Nike")
                .sizeSystem("EU")
                .sizeValue("42")
                .color("White")
                .sku(vT2.getSku())
                .unitPrice(new BigDecimal("5000.00"))
                .mrp(new BigDecimal("6000.00"))
                .quantity(1)
                .discountAmount(BigDecimal.ZERO)
                .itemTotal(new BigDecimal("5000.00"))
                .build());

        entityManager.flush();
        entityManager.clear();

        // =========================================================================
        // EXECUTE AND VERIFY QUERIES
        // =========================================================================

        // A. Brand Contribution Aggregation
        List<BrandContributionProjection> brandResults = saleItemRepository.aggregateBrandContribution("pg-contrib-tenant-1", null, null);
        assertThat(brandResults).isNotEmpty();

        BrandContributionProjection nikeResult = brandResults.stream()
                .filter(b -> "Nike".equals(b.getBrandName()))
                .findFirst().orElse(null);
        assertThat(nikeResult).isNotNull();
        assertThat(nikeResult.getBrandId()).isEqualTo(brandNike.getId());
        assertThat(nikeResult.getUnitsSold()).isEqualTo(2L);
        assertThat(nikeResult.getGrossSalesAmount()).isEqualByComparingTo("10000.00");
        assertThat(nikeResult.getDiscountAmount()).isEqualByComparingTo("500.00");
        assertThat(nikeResult.getNetItemSalesAmount()).isEqualByComparingTo("9500.00");

        BrandContributionProjection pumaResult = brandResults.stream()
                .filter(b -> "Puma".equals(b.getBrandName()))
                .findFirst().orElse(null);
        assertThat(pumaResult).isNotNull();
        assertThat(pumaResult.getUnitsSold()).isEqualTo(1L);
        assertThat(pumaResult.getNetItemSalesAmount()).isEqualByComparingTo("3000.00");

        BrandContributionProjection unbrandedResult = brandResults.stream()
                .filter(b -> "Unbranded".equals(b.getBrandName()))
                .findFirst().orElse(null);
        assertThat(unbrandedResult).isNotNull();
        assertThat(unbrandedResult.getBrandId()).isEqualTo(brandGeneric.getId());
        assertThat(unbrandedResult.getUnitsSold()).isEqualTo(1L);
        assertThat(unbrandedResult.getNetItemSalesAmount()).isEqualByComparingTo("1500.00");

        // Verify Cancelled and Tenant 2 excluded from Nike
        // Total Nike sold in tenant 1 should be 2, not 3 (cancelled excluded) or 4 (tenant 2 excluded)
        assertThat(nikeResult.getUnitsSold()).isEqualTo(2L);

        // B. Category Contribution Aggregation
        List<CategoryContributionProjection> catResults = saleItemRepository.aggregateCategoryContribution("pg-contrib-tenant-1", null, null);
        assertThat(catResults).isNotEmpty();

        CategoryContributionProjection sneakersResult = catResults.stream()
                .filter(c -> "Sneakers".equals(c.getCategoryName()))
                .findFirst().orElse(null);
        assertThat(sneakersResult).isNotNull();
        assertThat(sneakersResult.getCategoryId()).isEqualTo(catSneakers.getId());
        // 2 Nike + 1 Puma = 3 sneakers sold
        assertThat(sneakersResult.getUnitsSold()).isEqualTo(3L);
        // 9500 + 3000 = 12500 net
        assertThat(sneakersResult.getNetItemSalesAmount()).isEqualByComparingTo("12500.00");

        CategoryContributionProjection generalResult = catResults.stream()
                .filter(c -> "General".equals(c.getCategoryName()))
                .findFirst().orElse(null);
        assertThat(generalResult).isNotNull();
        assertThat(generalResult.getCategoryId()).isEqualTo(catGeneral.getId());
        assertThat(generalResult.getUnitsSold()).isEqualTo(1L);
        assertThat(generalResult.getNetItemSalesAmount()).isEqualByComparingTo("1500.00");

        // C. Article Contribution Aggregation
        List<ArticleContributionProjection> articleResults = saleItemRepository.aggregateArticleContribution("pg-contrib-tenant-1", null, null);
        assertThat(articleResults).isNotEmpty();

        ArticleContributionProjection articleNike = articleResults.stream()
                .filter(a -> "ART-NIKE-01".equals(a.getArticleNumber()))
                .findFirst().orElse(null);
        assertThat(articleNike).isNotNull();
        assertThat(articleNike.getBrandName()).isEqualTo("Nike");
        assertThat(articleNike.getCategoryName()).isEqualTo("Sneakers");
        assertThat(articleNike.getUnitsSold()).isEqualTo(2L);
        assertThat(articleNike.getNetItemSalesAmount()).isEqualByComparingTo("9500.00");

        // D. Return Attributions
        List<BrandReturnProjection> returnResults = returnItemRepository.aggregateBrandReturns("pg-contrib-tenant-1", null, null);
        assertThat(returnResults).isNotEmpty();
        BrandReturnProjection nikeReturn = returnResults.stream()
                .filter(r -> "Nike".equals(r.getBrandName()))
                .findFirst().orElse(null);
        assertThat(nikeReturn).isNotNull();
        assertThat(nikeReturn.getUnitsReturned()).isEqualTo(1L);
        assertThat(nikeReturn.getRefundAmount()).isEqualByComparingTo("4750.00");
    }

    @Test
    @DisplayName("PostgreSQL Integration: Cross-brand & cross-category exchange attribution prevents revenue double counting")
    void testExchange_CrossBrandAndCrossCategoryAttribution() {
        String testTenantId = "pg-contrib-tenant-ex";
        Tenant tenantEx = tenantRepository.findById(testTenantId).orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id(testTenantId)
                        .name("PG Contrib Exchange Tenant")
                        .subdomain("contrib-ex")
                        .status("ACTIVE")
                        .currency("INR")
                        .build()));

        User userEx = userRepository.save(User.builder()
                .tenantId(testTenantId)
                .username("user_ex_" + UUID.randomUUID().toString().substring(0, 8))
                .email("ex_" + UUID.randomUUID().toString().substring(0, 8) + "@test.com")
                .firstName("Exchange")
                .lastName("Cashier")
                .passwordHash("hash")
                .isActive(true)
                .build());

        Brand brandExNike = brandRepository.save(Brand.builder()
                .tenantId(testTenantId)
                .name("Nike")
                .code("NIKE_EX_" + UUID.randomUUID().toString().substring(0, 6))
                .build());

        Brand brandExPuma = brandRepository.save(Brand.builder()
                .tenantId(testTenantId)
                .name("Puma")
                .code("PUMA_EX_" + UUID.randomUUID().toString().substring(0, 6))
                .build());

        Category catExSneakers = categoryRepository.save(Category.builder()
                .tenantId(testTenantId)
                .name("Sneakers")
                .code("SNK_EX_" + UUID.randomUUID().toString().substring(0, 6))
                .build());

        Category catExFormal = categoryRepository.save(Category.builder()
                .tenantId(testTenantId)
                .name("Formal")
                .code("FRM_EX_" + UUID.randomUUID().toString().substring(0, 6))
                .build());

        // 1. Create Products & Variants
        // Product A: Nike Sneaker (₹5,000)
        Product pNikeEx = productRepository.save(Product.builder()
                .tenantId(testTenantId)
                .name("Nike Air Max")
                .articleNumber("ART-EX-NIKE")
                .brand(brandExNike)
                .category(catExSneakers)
                .gender("UNISEX")
                .build());

        ProductVariant vNikeEx = productVariantRepository.save(ProductVariant.builder()
                .tenantId(testTenantId)
                .product(pNikeEx)
                .sizeSystem(sizeSystem)
                .sizeValue("42")
                .color("White")
                .sku("SKU-EX-NK-42")
                .sellingPrice(new BigDecimal("5000.00"))
                .mrp(new BigDecimal("6000.00"))
                .build());

        // Product B: Puma Formal Shoe (₹6,500)
        Product pPumaEx = productRepository.save(Product.builder()
                .tenantId(testTenantId)
                .name("Puma Classic Leather")
                .articleNumber("ART-EX-PUMA")
                .brand(brandExPuma)
                .category(catExFormal)
                .gender("MEN")
                .build());

        ProductVariant vPumaEx = productVariantRepository.save(ProductVariant.builder()
                .tenantId(testTenantId)
                .product(pPumaEx)
                .sizeSystem(sizeSystem)
                .sizeValue("43")
                .color("Black")
                .sku("SKU-EX-PM-43")
                .sellingPrice(new BigDecimal("6500.00"))
                .mrp(new BigDecimal("7000.00"))
                .build());

        // 2. Original Sale: Customer buys Nike Sneaker for ₹5,000
        Sale originalSale = saleRepository.save(Sale.builder()
                .tenantId(testTenantId)
                .saleNumber("SALE-EX-" + UUID.randomUUID().toString().substring(0, 6))
                .publicAccessToken(UUID.randomUUID().toString())
                .salesperson(userEx)
                .salespersonName(userEx.getFirstName() + " " + userEx.getLastName())
                .subtotal(new BigDecimal("5000.00"))
                .taxRate(BigDecimal.ZERO)
                .taxAmount(BigDecimal.ZERO)
                .discountPercentage(BigDecimal.ZERO)
                .discountAmount(BigDecimal.ZERO)
                .grandTotal(new BigDecimal("5000.00"))
                .paidAmount(new BigDecimal("5000.00"))
                .paymentStatus("COMPLETED")
                .build());

        SaleItem itemEx = saleItemRepository.save(SaleItem.builder()
                .sale(originalSale)
                .tenantId(testTenantId)
                .variant(vNikeEx)
                .productName(pNikeEx.getName())
                .articleNumber(pNikeEx.getArticleNumber())
                .brandName("Nike")
                .sizeSystem("EU")
                .sizeValue("42")
                .color("White")
                .sku(vNikeEx.getSku())
                .unitPrice(new BigDecimal("5000.00"))
                .mrp(new BigDecimal("6000.00"))
                .quantity(1)
                .discountAmount(BigDecimal.ZERO)
                .itemTotal(new BigDecimal("5000.00"))
                .build());

        // 3. Counter Exchange: Customer returns Nike Sneaker (Credit: ₹5,000),
        //    takes Puma Formal (Cost: ₹6,500), pays ₹1,500 additional in CASH.
        ProductReturn exchangeReturn = productReturnRepository.save(ProductReturn.builder()
                .tenantId(testTenantId)
                .returnNumber("RET-EX-001")
                .returnType("EXCHANGE")
                .sale(originalSale)
                .originalSaleNumber(originalSale.getSaleNumber())
                .processedBy(userEx)
                .processedByName(userEx.getFirstName() + " " + userEx.getLastName())
                .totalReturnAmount(new BigDecimal("5000.00"))
                .replacementTotalAmount(new BigDecimal("6500.00"))
                .netRefundAmount(BigDecimal.ZERO)
                .additionalPaymentAmount(new BigDecimal("1500.00"))
                .additionalPaymentMethod("CASH")
                .reason("SIZE_EXCHANGE")
                .build());

        returnItemRepository.save(ReturnItem.builder()
                .productReturn(exchangeReturn)
                .tenantId(testTenantId)
                .saleItem(itemEx)
                .returnedVariant(vNikeEx)
                .productName(pNikeEx.getName())
                .articleNumber(pNikeEx.getArticleNumber())
                .brandName("Nike")
                .sizeSystem("EU")
                .sizeValue("42")
                .color("White")
                .sku(vNikeEx.getSku())
                .quantity(1)
                .unitPrice(new BigDecimal("5000.00"))
                .totalRefundAmount(new BigDecimal("5000.00"))
                .itemCondition("RESALABLE")
                .build());

        exchangeItemRepository.save(ExchangeItem.builder()
                .productReturn(exchangeReturn)
                .tenantId(testTenantId)
                .replacementVariant(vPumaEx)
                .productName(pPumaEx.getName())
                .articleNumber(pPumaEx.getArticleNumber())
                .brandName("Puma")
                .sizeSystem("EU")
                .sizeValue("43")
                .color("Black")
                .sku(vPumaEx.getSku())
                .quantity(1)
                .unitPrice(new BigDecimal("6500.00"))
                .totalPrice(new BigDecimal("6500.00"))
                .build());

        entityManager.flush();
        entityManager.clear();

        // 4. Test Repository Exchange Aggregations
        // A. Brand Exchanges
        List<BrandExchangeProjection> brandExchanges = exchangeItemRepository.aggregateBrandExchanges(testTenantId, null, null);
        assertThat(brandExchanges).hasSize(1);
        BrandExchangeProjection pumaEx = brandExchanges.get(0);
        assertThat(pumaEx.getBrandName()).isEqualTo("Puma");
        assertThat(pumaEx.getReplacementUnits()).isEqualTo(1L);
        assertThat(pumaEx.getReplacementValue()).isEqualByComparingTo("6500.00");

        // B. Category Exchanges
        List<CategoryExchangeProjection> catExchanges = exchangeItemRepository.aggregateCategoryExchanges(testTenantId, null, null);
        assertThat(catExchanges).hasSize(1);
        CategoryExchangeProjection formalEx = catExchanges.get(0);
        assertThat(formalEx.getCategoryName()).isEqualTo("Formal");
        assertThat(formalEx.getReplacementUnits()).isEqualTo(1L);
        assertThat(formalEx.getReplacementValue()).isEqualByComparingTo("6500.00");

        // 5. Test Full Service Contribution Report
        BrandCategoryContributionDto report = reportsAnalyticsService.generateBrandCategoryContribution(testTenantId, null, null);

        assertThat(report).isNotNull();
        assertThat(report.getMetricSemantics()).isEqualTo("POS_DIRECT_SALES_WITH_SEPARATE_RETURNS_AND_EXCHANGES");

        // Critical Double-Counting Prevention Checks:
        // Total POS gross/net sales MUST reflect direct sales (₹5,000), NOT replacement merchandise (₹6,500)
        // or replacement plus additional payment (₹6,500 + ₹1,500 = ₹8,000) or total sales plus replacement (₹11,500).
        assertThat(report.getTotalGrossSales()).isEqualByComparingTo("5000.00");
        assertThat(report.getTotalNetSales()).isEqualByComparingTo("5000.00");
        assertThat(report.getTotalUnitsSold()).isEqualTo(1L);

        // Verify Nike Brand Contribution:
        // Sales = ₹5,000, 1 unit sold; Return = 1 unit (₹5,000 refund); Replacements = 0 units (₹0)
        BrandContributionDto nikeDto = report.getBrands().stream()
                .filter(b -> "Nike".equals(b.getBrandName()))
                .findFirst().orElse(null);
        assertThat(nikeDto).isNotNull();
        assertThat(nikeDto.getNetItemSalesAmount()).isEqualByComparingTo("5000.00");
        assertThat(nikeDto.getUnitsSold()).isEqualTo(1L);
        assertThat(nikeDto.getReturnedUnits()).isEqualTo(1L);
        assertThat(nikeDto.getReturnedRefundAmount()).isEqualByComparingTo("5000.00");
        assertThat(nikeDto.getReplacementUnits()).isEqualTo(0L);
        assertThat(nikeDto.getReplacementValue()).isEqualByComparingTo("0.00");

        // Verify Puma Brand Contribution:
        // Sales = ₹0, 0 units sold; Return = 0 units; Replacements = 1 unit (₹6,500 replacement value)
        BrandContributionDto pumaDto = report.getBrands().stream()
                .filter(b -> "Puma".equals(b.getBrandName()))
                .findFirst().orElse(null);
        assertThat(pumaDto).isNotNull();
        assertThat(pumaDto.getNetItemSalesAmount()).isEqualByComparingTo("0.00");
        assertThat(pumaDto.getUnitsSold()).isEqualTo(0L);
        assertThat(pumaDto.getReturnedUnits()).isEqualTo(0L);
        assertThat(pumaDto.getReturnedRefundAmount()).isEqualByComparingTo("0.00");
        assertThat(pumaDto.getReplacementUnits()).isEqualTo(1L);
        assertThat(pumaDto.getReplacementValue()).isEqualByComparingTo("6500.00");

        // Verify Sneakers Category:
        // Sales = ₹5,000, 1 unit sold; Return = 1 unit; Replacements = 0
        CategoryContributionDto sneakersDto = report.getCategories().stream()
                .filter(c -> "Sneakers".equals(c.getCategoryName()))
                .findFirst().orElse(null);
        assertThat(sneakersDto).isNotNull();
        assertThat(sneakersDto.getNetItemSalesAmount()).isEqualByComparingTo("5000.00");
        assertThat(sneakersDto.getUnitsSold()).isEqualTo(1L);
        assertThat(sneakersDto.getReturnedUnits()).isEqualTo(1L);
        assertThat(sneakersDto.getReplacementUnits()).isEqualTo(0L);

        // Verify Formal Category:
        // Sales = ₹0, 0 units sold; Return = 0; Replacements = 1 unit (₹6,500 value)
        CategoryContributionDto formalDto = report.getCategories().stream()
                .filter(c -> "Formal".equals(c.getCategoryName()))
                .findFirst().orElse(null);
        assertThat(formalDto).isNotNull();
        assertThat(formalDto.getNetItemSalesAmount()).isEqualByComparingTo("0.00");
        assertThat(formalDto.getUnitsSold()).isEqualTo(0L);
        assertThat(formalDto.getReplacementUnits()).isEqualTo(1L);
        assertThat(formalDto.getReplacementValue()).isEqualByComparingTo("6500.00");
    }
}
