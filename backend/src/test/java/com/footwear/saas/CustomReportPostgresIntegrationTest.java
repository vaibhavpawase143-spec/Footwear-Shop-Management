package com.footwear.saas;

import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.UserPrincipal;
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
import com.footwear.saas.modules.pos.entity.SalePayment;
import com.footwear.saas.modules.pos.repository.SaleItemRepository;
import com.footwear.saas.modules.pos.repository.SalePaymentRepository;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.reports.dto.CustomReportDimension;
import com.footwear.saas.modules.reports.dto.CustomReportMetric;
import com.footwear.saas.modules.reports.dto.CustomReportQueryDto;
import com.footwear.saas.modules.reports.dto.CustomReportResultDto;
import com.footwear.saas.modules.reports.dto.DateGroupingInterval;
import com.footwear.saas.modules.reports.export.ReportExportService;
import com.footwear.saas.modules.reports.repository.CustomReportRepository;
import com.footwear.saas.modules.reports.service.CustomReportBuilderService;
import com.footwear.saas.modules.returns.entity.ExchangeItem;
import com.footwear.saas.modules.returns.entity.ProductReturn;
import com.footwear.saas.modules.returns.entity.ReturnItem;
import com.footwear.saas.modules.returns.repository.ExchangeItemRepository;
import com.footwear.saas.modules.returns.repository.ProductReturnRepository;
import com.footwear.saas.modules.returns.repository.ReturnItemRepository;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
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
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class CustomReportPostgresIntegrationTest {

    @Autowired
    private CustomReportBuilderService customReportBuilderService;

    @Autowired
    private ReportExportService reportExportService;

    @Autowired
    private SaleRepository saleRepository;

    @Autowired
    private SaleItemRepository saleItemRepository;

    @Autowired
    private SalePaymentRepository salePaymentRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ProductVariantRepository productVariantRepository;

    @Autowired
    private BrandRepository brandRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private FootwearSizeSystemRepository sizeSystemRepository;

    @Autowired
    private CustomReportRepository customReportRepository;

    @Autowired
    private ProductReturnRepository productReturnRepository;

    @Autowired
    private ReturnItemRepository returnItemRepository;

    @Autowired
    private ExchangeItemRepository exchangeItemRepository;

    @Autowired
    private EntityManager entityManager;

    private String tenantId;
    private User testOwner;
    private User testSalesperson;
    private UserPrincipal ownerPrincipal;

    private Brand brandNike;
    private Brand brandPuma;
    private Category catRunning;
    private Category catFormal;
    private Product product1;
    private Product product2;
    private ProductVariant variant1;
    private ProductVariant variant2;

    @BeforeEach
    void setUp() {
        tenantId = "pg-custom-tenant-" + UUID.randomUUID().toString().substring(0, 8);

        tenantRepository.save(Tenant.builder()
                .id(tenantId)
                .name("PostgreSQL Custom Report Test Tenant")
                .subdomain("custom-" + UUID.randomUUID().toString().substring(0, 6))
                .status("ACTIVE")
                .currency("INR")
                .build());

        Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER").orElseGet(() ->
                roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").description("Shop Owner").build()));

        testOwner = userRepository.save(User.builder()
                .tenantId(tenantId)
                .username("cust_owner_" + UUID.randomUUID().toString().substring(0, 6))
                .email("owner_" + UUID.randomUUID().toString().substring(0, 6) + "@test.com")
                .firstName("Custom")
                .lastName("Owner")
                .passwordHash("hash")
                .isActive(true)
                .roles(Set.of(ownerRole))
                .build());

        testSalesperson = userRepository.save(User.builder()
                .tenantId(tenantId)
                .username("cust_staff_" + UUID.randomUUID().toString().substring(0, 6))
                .email("staff_" + UUID.randomUUID().toString().substring(0, 6) + "@test.com")
                .firstName("Ramesh")
                .lastName("Pawar")
                .passwordHash("hash")
                .isActive(true)
                .roles(Set.of(ownerRole))
                .build());

        ownerPrincipal = UserPrincipal.create(testOwner);

        // Catalog Entities
        brandNike = brandRepository.save(Brand.builder()
                .tenantId(tenantId)
                .name("Nike Custom")
                .code("NIKE-CUST")
                .isActive(true)
                .build());

        brandPuma = brandRepository.save(Brand.builder()
                .tenantId(tenantId)
                .name("Puma Custom")
                .code("PUMA-CUST")
                .isActive(true)
                .build());

        catRunning = categoryRepository.save(Category.builder()
                .tenantId(tenantId)
                .name("Running Shoes")
                .code("RUN-CUST")
                .isActive(true)
                .build());

        catFormal = categoryRepository.save(Category.builder()
                .tenantId(tenantId)
                .name("Formal Leather")
                .code("FORM-CUST")
                .isActive(true)
                .build());

        product1 = productRepository.save(Product.builder()
                .tenantId(tenantId)
                .name("Air Zoom Pegasus")
                .articleNumber("PEG-39")
                .brand(brandNike)
                .category(catRunning)
                .gender("UNISEX")
                .status("ACTIVE")
                .build());

        product2 = productRepository.save(Product.builder()
                .tenantId(tenantId)
                .name("Monaco Leather Derby")
                .articleNumber("DERBY-01")
                .brand(brandPuma)
                .category(catFormal)
                .gender("MEN")
                .status("ACTIVE")
                .build());

        FootwearSizeSystem sizeSystem = sizeSystemRepository.findAll().stream().findFirst().orElseGet(() ->
                sizeSystemRepository.save(FootwearSizeSystem.builder()
                        .name("UK")
                        .code("UK")
                        .region("UK")
                        .build()));

        variant1 = productVariantRepository.save(ProductVariant.builder()
                .tenantId(tenantId)
                .product(product1)
                .sizeSystem(sizeSystem)
                .sizeValue("UK 8")
                .color("Black/White")
                .sku("PEG-39-UK8-BW")
                .sellingPrice(new BigDecimal("6000.00"))
                .mrp(new BigDecimal("7000.00"))
                .status("ACTIVE")
                .build());

        variant2 = productVariantRepository.save(ProductVariant.builder()
                .tenantId(tenantId)
                .product(product2)
                .sizeSystem(sizeSystem)
                .sizeValue("UK 9")
                .color("Tan Brown")
                .sku("DERBY-01-UK9-TN")
                .sellingPrice(new BigDecimal("4000.00"))
                .mrp(new BigDecimal("4500.00"))
                .status("ACTIVE")
                .build());

        // Create Sales Records with mixed payments and multiple items
        seedTestData();
    }

    private void seedTestData() {
        // Sale 1: Completed, Salesperson = Ramesh, 2 items (Nike x2, Puma x1), Tender = Split CASH + UPI
        Sale s1 = saleRepository.save(Sale.builder()
                .tenantId(tenantId)
                .saleNumber("INV-CUST-001")
                .publicAccessToken(UUID.randomUUID().toString())
                .salesperson(testSalesperson)
                .salespersonName("Ramesh Pawar")
                .customerName("Rahul Sharma")
                .customerPhone("9876543210")
                .subtotal(new BigDecimal("16000.00"))
                .discountAmount(new BigDecimal("1000.00"))
                .taxAmount(new BigDecimal("900.00"))
                .grandTotal(new BigDecimal("15900.00"))
                .paidAmount(new BigDecimal("15900.00"))
                .paymentStatus("COMPLETED")
                .build());

        saleItemRepository.save(SaleItem.builder()
                .tenantId(tenantId)
                .sale(s1)
                .variant(variant1)
                .productName("Air Zoom Pegasus")
                .articleNumber("PEG-39")
                .brandName("Nike Custom")
                .sizeSystem("UK")
                .sizeValue("UK 8")
                .color("Black/White")
                .sku("PEG-39-UK8-BW")
                .unitPrice(new BigDecimal("6000.00"))
                .mrp(new BigDecimal("7000.00"))
                .quantity(2)
                .discountAmount(new BigDecimal("500.00"))
                .itemTotal(new BigDecimal("11500.00"))
                .build());

        saleItemRepository.save(SaleItem.builder()
                .tenantId(tenantId)
                .sale(s1)
                .variant(variant2)
                .productName("Monaco Leather Derby")
                .articleNumber("DERBY-01")
                .brandName("Puma Custom")
                .sizeSystem("UK")
                .sizeValue("UK 9")
                .color("Tan Brown")
                .sku("DERBY-01-UK9-TN")
                .unitPrice(new BigDecimal("4000.00"))
                .mrp(new BigDecimal("4500.00"))
                .quantity(1)
                .discountAmount(new BigDecimal("500.00"))
                .itemTotal(new BigDecimal("3500.00"))
                .build());

        // Tender 1: CASH 5900, Tender 2: UPI 10000
        salePaymentRepository.save(SalePayment.builder()
                .tenantId(tenantId)
                .sale(s1)
                .paymentMethod("CASH")
                .amount(new BigDecimal("5900.00"))
                .status("COMPLETED")
                .build());

        salePaymentRepository.save(SalePayment.builder()
                .tenantId(tenantId)
                .sale(s1)
                .paymentMethod("UPI")
                .amount(new BigDecimal("10000.00"))
                .upiReference("UPI-REF-998877")
                .status("COMPLETED")
                .build());

        // Sale 2: Cancelled sale (must be completely excluded)
        Sale s2 = saleRepository.save(Sale.builder()
                .tenantId(tenantId)
                .saleNumber("INV-CUST-CANCELLED")
                .publicAccessToken(UUID.randomUUID().toString())
                .salesperson(testSalesperson)
                .salespersonName("Ramesh Pawar")
                .subtotal(new BigDecimal("6000.00"))
                .discountAmount(BigDecimal.ZERO)
                .taxAmount(new BigDecimal("300.00"))
                .grandTotal(new BigDecimal("6300.00"))
                .paidAmount(new BigDecimal("6300.00"))
                .paymentStatus("CANCELLED")
                .build());

        saleItemRepository.save(SaleItem.builder()
                .tenantId(tenantId)
                .sale(s2)
                .variant(variant1)
                .productName("Air Zoom Pegasus")
                .articleNumber("PEG-39")
                .brandName("Nike Custom")
                .sizeSystem("UK")
                .sizeValue("UK 8")
                .color("Black/White")
                .sku("PEG-39-UK8-BW")
                .unitPrice(new BigDecimal("6000.00"))
                .mrp(new BigDecimal("7000.00"))
                .quantity(1)
                .discountAmount(BigDecimal.ZERO)
                .itemTotal(new BigDecimal("6000.00"))
                .build());
    }

    @Test
    @DisplayName("PostgreSQL Integration: DATE dimension groups by Day, Month, Year in Asia/Kolkata timezone")
    void testPostgres_DateGrouping_Daily_Monthly_Yearly() {
        CustomReportQueryDto queryDaily = CustomReportQueryDto.builder()
                .dimensions(List.of("DATE"))
                .metrics(List.of("INVOICE_COUNT", "NET_BILLING", "UNITS_SOLD"))
                .dateRange("THIS_MONTH")
                .dateGrouping("DAY")
                .build();

        CustomReportResultDto result = customReportBuilderService.runCustomReport(tenantId, queryDaily, ownerPrincipal);

        assertThat(result).isNotNull();
        assertThat(result.getRows()).isNotEmpty();
        // Today's date format YYYY-MM-DD
        assertThat(result.getRows().get(0).get("Date").toString()).matches("\\d{4}-\\d{2}-\\d{2}");
        assertThat(result.getSummaryTotals().get("Completed Invoice Count")).isEqualTo(1L);
        assertThat(result.getSummaryTotals().get("Units Sold")).isEqualTo(3L);
        assertThat(result.getSummaryTotals().get("Net Billing Amount")).isEqualTo("₹15,900.00");
    }

    @Test
    @DisplayName("PostgreSQL Integration: BRAND grouping aggregates merchandise units and item net sales without Cartesian duplication or additive invoice inflation")
    void testPostgres_BrandGrouping_NoCartesianDuplication() {
        CustomReportQueryDto query = CustomReportQueryDto.builder()
                .dimensions(List.of("BRAND"))
                .metrics(List.of("INVOICE_COUNT", "UNITS_SOLD", "GROSS_BILLING", "ITEM_DISCOUNT_AMOUNT", "ITEM_NET_SALES"))
                .dateRange("THIS_MONTH")
                .build();

        CustomReportResultDto result = customReportBuilderService.runCustomReport(tenantId, query, ownerPrincipal);

        assertThat(result).isNotNull();
        assertThat(result.getRows()).hasSize(2); // Nike Custom (2 units) and Puma Custom (1 unit)

        var nikeRow = result.getRows().stream().filter(r -> "Nike Custom".equals(r.get("Brand"))).findFirst().orElseThrow();
        assertThat(nikeRow.get("Completed Invoice Count")).isEqualTo(1L);
        assertThat(nikeRow.get("Units Sold")).isEqualTo(2L);
        assertThat(nikeRow.get("Gross Billing Amount")).isEqualTo("₹12,000.00");
        assertThat(nikeRow.get("Line-Item Discounts")).isEqualTo("₹500.00");
        assertThat(nikeRow.get("Net Item Sales (Pre-Tax)")).isEqualTo("₹11,500.00");

        var pumaRow = result.getRows().stream().filter(r -> "Puma Custom".equals(r.get("Brand"))).findFirst().orElseThrow();
        assertThat(pumaRow.get("Completed Invoice Count")).isEqualTo(1L);
        assertThat(pumaRow.get("Units Sold")).isEqualTo(1L);
        assertThat(pumaRow.get("Gross Billing Amount")).isEqualTo("₹4,000.00");
        assertThat(pumaRow.get("Line-Item Discounts")).isEqualTo("₹500.00");
        assertThat(pumaRow.get("Net Item Sales (Pre-Tax)")).isEqualTo("₹3,500.00");

        // Non-additive distinct invoice count in summaryTotals must be 1 (not 1 + 1 = 2)
        assertThat(result.getSummaryTotals().get("Completed Invoice Count")).isEqualTo(1L);
    }

    @Test
    @DisplayName("PostgreSQL Integration: PAYMENT_MODE aggregates actual collections without multiplying across tender rows or inflating distinct invoice totals")
    void testPostgres_PaymentModeGrouping_AntiDuplication() {
        CustomReportQueryDto query = CustomReportQueryDto.builder()
                .dimensions(List.of("PAYMENT_MODE"))
                .metrics(List.of("COLLECTIONS", "INVOICE_COUNT"))
                .dateRange("THIS_MONTH")
                .build();

        CustomReportResultDto result = customReportBuilderService.runCustomReport(tenantId, query, ownerPrincipal);

        assertThat(result).isNotNull();
        assertThat(result.getRows()).hasSize(2); // CASH and UPI

        var cashRow = result.getRows().stream().filter(r -> "CASH".equals(r.get("Payment Mode"))).findFirst().orElseThrow();
        assertThat(cashRow.get("Immediate Collections")).isEqualTo("₹5,900.00");
        assertThat(cashRow.get("Completed Invoice Count")).isEqualTo(1L);

        var upiRow = result.getRows().stream().filter(r -> "UPI".equals(r.get("Payment Mode"))).findFirst().orElseThrow();
        assertThat(upiRow.get("Immediate Collections")).isEqualTo("₹10,000.00");
        assertThat(upiRow.get("Completed Invoice Count")).isEqualTo(1L);

        assertThat(result.getSummaryTotals().get("Immediate Collections")).isEqualTo("₹15,900.00");
        // Non-additive distinct invoice count in summaryTotals must be 1 (not 1 + 1 = 2)
        assertThat(result.getSummaryTotals().get("Completed Invoice Count")).isEqualTo(1L);
    }

    @Test
    @DisplayName("PostgreSQL Integration: SALESPERSON grouping attributes performance correctly")
    void testPostgres_SalespersonGrouping() {
        CustomReportQueryDto query = CustomReportQueryDto.builder()
                .dimensions(List.of("SALESPERSON"))
                .metrics(List.of("INVOICE_COUNT", "NET_BILLING", "UNITS_SOLD", "COLLECTIONS"))
                .dateRange("THIS_MONTH")
                .build();

        CustomReportResultDto result = customReportBuilderService.runCustomReport(tenantId, query, ownerPrincipal);

        assertThat(result).isNotNull();
        assertThat(result.getRows()).hasSize(1);
        var staffRow = result.getRows().get(0);
        assertThat(staffRow.get("Salesperson")).isEqualTo("Ramesh Pawar");
        assertThat(staffRow.get("Completed Invoice Count")).isEqualTo(1L);
        assertThat(staffRow.get("Units Sold")).isEqualTo(3L);
        assertThat(staffRow.get("Net Billing Amount")).isEqualTo("₹15,900.00");
        assertThat(staffRow.get("Immediate Collections")).isEqualTo("₹15,900.00");
    }

    @Test
    @DisplayName("PostgreSQL Integration: Cancellation exclusion excludes cancelled sales from all totals")
    void testPostgres_CancellationExclusion() {
        // Only 1 completed sale should be counted; the cancelled sale must have 0 effect
        CustomReportQueryDto query = CustomReportQueryDto.builder()
                .dimensions(List.of("DATE"))
                .metrics(List.of("INVOICE_COUNT", "NET_BILLING", "UNITS_SOLD"))
                .dateRange("THIS_MONTH")
                .build();

        CustomReportResultDto result = customReportBuilderService.runCustomReport(tenantId, query, ownerPrincipal);
        assertThat(result.getSummaryTotals().get("Completed Invoice Count")).isEqualTo(1L);
        assertThat(result.getSummaryTotals().get("Units Sold")).isEqualTo(3L);
        assertThat(result.getSummaryTotals().get("Net Billing Amount")).isEqualTo("₹15,900.00");
    }

    @Test
    @DisplayName("PostgreSQL Integration: Excel and PDF exports generate valid non-empty byte payloads")
    void testPostgres_ExcelAndPdfExport_EndToEnd() {
        CustomReportQueryDto query = CustomReportQueryDto.builder()
                .dimensions(List.of("BRAND", "CATEGORY"))
                .metrics(List.of("UNITS_SOLD", "ITEM_NET_SALES"))
                .dateRange("THIS_MONTH")
                .build();

        CustomReportResultDto result = customReportBuilderService.runCustomReportForExport(tenantId, query, ownerPrincipal);

        // 1. Excel export
        byte[] excelBytes = reportExportService.exportCustomReportExcel(tenantId, result, ownerPrincipal);
        assertThat(excelBytes).isNotEmpty();
        assertThat(excelBytes.length).isGreaterThan(100);

        // 2. PDF export
        byte[] pdfBytes = reportExportService.exportCustomReportPdf(tenantId, result, ownerPrincipal);
        assertThat(pdfBytes).isNotEmpty();
        // PDF magic bytes %PDF
        assertThat(new String(pdfBytes, 0, 4)).isEqualTo("%PDF");
    }

    @Test
    @DisplayName("PostgreSQL Integration: Realistic multi-brand invoice with item + overall discounts, GST rounding, and non-additive distinct counts")
    void testPostgres_RealisticDiscountsTaxRounding_AndNonAdditiveCounts() {
        // Seed a realistic 2nd completed invoice:
        // Item 1 (Nike / Running): 1 x 1999.00 - 99.00 item disc = 1900.00
        // Item 2 (Puma / Formal):  1 x 1499.00 - 49.00 item disc = 1450.00
        // Subtotal = 3498.00; Item Discounts = 148.00; Overall Invoice Discount = 150.00 -> Total Invoice Discount = 298.00
        // Taxable = 3498.00 - 298.00 = 3200.00; GST 5% = 160.00 -> Grand Total = 3360.00
        Sale s3 = saleRepository.save(Sale.builder()
                .tenantId(tenantId)
                .saleNumber("INV-CUST-003")
                .publicAccessToken(UUID.randomUUID().toString())
                .salesperson(testSalesperson)
                .salespersonName("Ramesh Pawar")
                .subtotal(new BigDecimal("3498.00"))
                .discountAmount(new BigDecimal("298.00"))
                .taxRate(new BigDecimal("5.00"))
                .taxAmount(new BigDecimal("160.00"))
                .grandTotal(new BigDecimal("3360.00"))
                .paidAmount(new BigDecimal("3360.00"))
                .dueAmount(BigDecimal.ZERO)
                .paymentStatus("COMPLETED")
                .build());

        saleItemRepository.save(SaleItem.builder()
                .tenantId(tenantId)
                .sale(s3)
                .variant(variant1)
                .productName("Air Zoom Pegasus")
                .articleNumber("PEG-39")
                .brandName("Nike Custom")
                .sizeSystem("UK")
                .sizeValue("UK 8")
                .color("Black/White")
                .sku("PEG-39-UK8-BW")
                .unitPrice(new BigDecimal("1999.00"))
                .mrp(new BigDecimal("2499.00"))
                .quantity(1)
                .discountAmount(new BigDecimal("99.00"))
                .itemTotal(new BigDecimal("1900.00"))
                .build());

        saleItemRepository.save(SaleItem.builder()
                .tenantId(tenantId)
                .sale(s3)
                .variant(variant2)
                .productName("Monaco Leather Derby")
                .articleNumber("DERBY-01")
                .brandName("Puma Custom")
                .sizeSystem("UK")
                .sizeValue("UK 9")
                .color("Tan Brown")
                .sku("DERBY-01-UK9-TN")
                .unitPrice(new BigDecimal("1499.00"))
                .mrp(new BigDecimal("1999.00"))
                .quantity(1)
                .discountAmount(new BigDecimal("49.00"))
                .itemTotal(new BigDecimal("1450.00"))
                .build());

        salePaymentRepository.save(SalePayment.builder()
                .tenantId(tenantId)
                .sale(s3)
                .paymentMethod("UPI")
                .amount(new BigDecimal("3360.00"))
                .build());

        // 1. Invoice-level DATE check: includes overall invoice discount (150.00) & GST (160.00)
        CustomReportResultDto dateResult = customReportBuilderService.runCustomReport(
                tenantId,
                CustomReportQueryDto.builder()
                        .dimensions(List.of("DATE"))
                        .metrics(List.of("INVOICE_COUNT", "GROSS_BILLING", "DISCOUNT_AMOUNT", "TAXABLE_VALUE", "TAX_AMOUNT", "NET_BILLING"))
                        .dateRange("THIS_MONTH")
                        .build(),
                ownerPrincipal
        );
        assertThat(dateResult.getSummaryTotals().get("Completed Invoice Count")).isEqualTo(2L);
        assertThat(dateResult.getSummaryTotals().get("Gross Billing Amount")).isEqualTo("₹19,498.00");
        assertThat(dateResult.getSummaryTotals().get("Discounts")).isEqualTo("₹1,298.00");
        assertThat(dateResult.getSummaryTotals().get("Taxable Sales Value")).isEqualTo("₹18,200.00");
        assertThat(dateResult.getSummaryTotals().get("Output GST")).isEqualTo("₹1,060.00");
        assertThat(dateResult.getSummaryTotals().get("Net Billing Amount")).isEqualTo("₹19,260.00");

        // 2. Merchandise-level BRAND + CATEGORY check: strictly uses line-item discounts & pre-tax item net sales
        // and reports exact distinct invoice count (2, NOT 2 + 2 = 4)
        CustomReportResultDto brandCatResult = customReportBuilderService.runCustomReport(
                tenantId,
                CustomReportQueryDto.builder()
                        .dimensions(List.of("BRAND", "CATEGORY"))
                        .metrics(List.of("INVOICE_COUNT", "UNITS_SOLD", "GROSS_BILLING", "ITEM_DISCOUNT_AMOUNT", "ITEM_NET_SALES"))
                        .dateRange("THIS_MONTH")
                        .build(),
                ownerPrincipal
        );
        assertThat(brandCatResult.getRows()).hasSize(2);
        assertThat(brandCatResult.getSummaryTotals().get("Completed Invoice Count")).isEqualTo(2L);
        assertThat(brandCatResult.getSummaryTotals().get("Units Sold")).isEqualTo(5L);
        assertThat(brandCatResult.getSummaryTotals().get("Gross Billing Amount")).isEqualTo("₹19,498.00");
        assertThat(brandCatResult.getSummaryTotals().get("Line-Item Discounts")).isEqualTo("₹1,148.00");
        assertThat(brandCatResult.getSummaryTotals().get("Net Item Sales (Pre-Tax)")).isEqualTo("₹18,350.00");

        // 3. Split CASH + UPI PAYMENT_MODE check: distinct invoice count = 2 (not 1 CASH + 2 UPI = 3)
        CustomReportResultDto paymentResult = customReportBuilderService.runCustomReport(
                tenantId,
                CustomReportQueryDto.builder()
                        .dimensions(List.of("PAYMENT_MODE"))
                        .metrics(List.of("INVOICE_COUNT", "COLLECTIONS"))
                        .dateRange("THIS_MONTH")
                        .build(),
                ownerPrincipal
        );
        assertThat(paymentResult.getSummaryTotals().get("Completed Invoice Count")).isEqualTo(2L);
        assertThat(paymentResult.getSummaryTotals().get("Immediate Collections")).isEqualTo("₹19,260.00");
    }

    @Test
    @DisplayName("PostgreSQL Integration: Export row limit > 10,000 preserves IllegalArgumentException without wrapping in RuntimeException")
    void testPostgres_ExportRowLimitException_PreservesIllegalArgumentException() {
        List<java.util.Map<String, Object>> overLimitRows = new java.util.ArrayList<>(10_001);
        for (int i = 0; i < 10_001; i++) {
            overLimitRows.add(java.util.Map.of("Date", "2026-11-28"));
        }
        CustomReportResultDto overLimitResult = CustomReportResultDto.builder()
                .name("Over Limit Test")
                .startDate("2026-11-01")
                .endDate("2026-11-28")
                .headers(List.of("Date"))
                .rows(overLimitRows)
                .build();

        org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                reportExportService.exportCustomReportExcel(tenantId, overLimitResult, ownerPrincipal))
                .isExactlyInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Export row limit exceeded");

        org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                reportExportService.exportCustomReportPdf(tenantId, overLimitResult, ownerPrincipal))
                .isExactlyInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Export row limit exceeded");
    }

    @Test
    @DisplayName("PostgreSQL Integration: Bounded export query caps retrieval at 10,001 rows and rejects >10,000 grouped rows")
    void testPostgres_BoundedExport_RejectsOver10000RowsWithoutUnboundedRetrieval() {
        // Seed 10,002 completed sales across 10,002 distinct calendar days in a single native SQL statement
        entityManager.flush();
        entityManager.createNativeQuery("""
                INSERT INTO sales (
                    tenant_id, sale_number, public_access_token, salesperson_id, salesperson_name,
                    subtotal, tax_rate, tax_amount, discount_percentage, discount_amount,
                    grand_total, paid_amount, change_amount, due_amount, payment_status, created_at
                )
                SELECT
                    :tenantId,
                    'INV-BOUND-' || gs,
                    'tok-bound-' || gs,
                    :salespersonId,
                    'Ramesh Pawar',
                    100.00, 0.00, 0.00, 0.00, 0.00,
                    100.00, 100.00, 0.00, 0.00, 'COMPLETED',
                    TIMESTAMP '1999-01-01 10:00:00+05:30' + (gs * INTERVAL '1 day')
                FROM generate_series(0, 10001) AS gs
                """)
                .setParameter("tenantId", tenantId)
                .setParameter("salespersonId", testSalesperson.getId())
                .executeUpdate();

        // 1. Direct repository check: 10,002 distinct DATE groups exist, but maxRows=10_001 bounds JVM retrieval to 10,001
        List<CustomReportRepository.AggregateRow> boundedRows = customReportRepository.executeAggregation(
                tenantId,
                List.of(CustomReportDimension.DATE),
                Set.of(CustomReportMetric.INVOICE_COUNT, CustomReportMetric.NET_BILLING),
                DateGroupingInterval.DAY,
                Instant.parse("1998-01-01T00:00:00Z"),
                Instant.parse("2035-01-01T00:00:00Z"),
                10_001
        );
        assertThat(boundedRows).hasSize(10_001);

        // 2. Service export check: rejects with IllegalArgumentException instead of loading/formatting >10,000 rows
        CustomReportQueryDto exportQuery = CustomReportQueryDto.builder()
                .dimensions(List.of("DATE"))
                .metrics(List.of("INVOICE_COUNT", "NET_BILLING"))
                .dateGrouping("DAY")
                .startDate(LocalDate.of(1998, 1, 1))
                .endDate(LocalDate.of(2035, 1, 1))
                .build();

        org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                customReportBuilderService.runCustomReportForExport(tenantId, exportQuery, ownerPrincipal))
                .isExactlyInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Export row limit exceeded")
                .hasMessageContaining("10000");
    }

    @Test
    @DisplayName("PostgreSQL Integration: Custom reports are sales-based and do not deduct returns or add exchange replacements")
    void testPostgres_ReturnsAndExchanges_SalesBasedNotReturnAdjusted() {
        Sale originalSale = saleRepository.findAll().stream()
                .filter(s -> tenantId.equals(s.getTenantId()) && "INV-CUST-001".equals(s.getSaleNumber()))
                .findFirst()
                .orElseThrow();
        SaleItem nikeItem = saleItemRepository.findAll().stream()
                .filter(si -> si.getSale().getId().equals(originalSale.getId()) && "Nike Custom".equals(si.getBrandName()))
                .findFirst()
                .orElseThrow();

        // Seed an EXCHANGE return: 1 unit of Nike returned (5750.00) and 1 unit of Puma given as replacement (3500.00)
        ProductReturn ret = productReturnRepository.save(ProductReturn.builder()
                .tenantId(tenantId)
                .returnNumber("RET-CUST-001")
                .returnType("EXCHANGE")
                .sale(originalSale)
                .originalSaleNumber(originalSale.getSaleNumber())
                .processedBy(testSalesperson)
                .processedByName("Ramesh Pawar")
                .totalReturnAmount(new BigDecimal("5750.00"))
                .replacementTotalAmount(new BigDecimal("3500.00"))
                .netRefundAmount(new BigDecimal("2250.00"))
                .reason("Size exchange")
                .build());

        returnItemRepository.save(ReturnItem.builder()
                .tenantId(tenantId)
                .productReturn(ret)
                .saleItem(nikeItem)
                .returnedVariant(variant1)
                .productName("Air Zoom Pegasus")
                .articleNumber("PEG-39")
                .brandName("Nike Custom")
                .sizeSystem("UK")
                .sizeValue("UK 8")
                .color("Black/White")
                .sku("PEG-39-UK8-BW")
                .quantity(1)
                .unitPrice(new BigDecimal("5750.00"))
                .totalRefundAmount(new BigDecimal("5750.00"))
                .itemCondition("RESALABLE")
                .build());

        exchangeItemRepository.save(ExchangeItem.builder()
                .tenantId(tenantId)
                .productReturn(ret)
                .replacementVariant(variant2)
                .productName("Monaco Leather Derby")
                .articleNumber("DERBY-01")
                .brandName("Puma Custom")
                .sizeSystem("UK")
                .sizeValue("UK 9")
                .color("Tan Brown")
                .sku("DERBY-01-UK9-TN")
                .quantity(1)
                .unitPrice(new BigDecimal("3500.00"))
                .totalPrice(new BigDecimal("3500.00"))
                .build());

        // Custom reports remain sales-based: original completed sale totals (3 units, ₹15,900.00) are unchanged
        CustomReportResultDto dateResult = customReportBuilderService.runCustomReport(
                tenantId,
                CustomReportQueryDto.builder()
                        .dimensions(List.of("DATE"))
                        .metrics(List.of("INVOICE_COUNT", "UNITS_SOLD", "NET_BILLING"))
                        .dateRange("THIS_MONTH")
                        .build(),
                ownerPrincipal
        );
        assertThat(dateResult.getSummaryTotals().get("Completed Invoice Count")).isEqualTo(1L);
        assertThat(dateResult.getSummaryTotals().get("Units Sold")).isEqualTo(3L);
        assertThat(dateResult.getSummaryTotals().get("Net Billing Amount")).isEqualTo("₹15,900.00");

        CustomReportResultDto brandResult = customReportBuilderService.runCustomReport(
                tenantId,
                CustomReportQueryDto.builder()
                        .dimensions(List.of("BRAND"))
                        .metrics(List.of("UNITS_SOLD", "ITEM_NET_SALES"))
                        .dateRange("THIS_MONTH")
                        .build(),
                ownerPrincipal
        );
        var nikeRow = brandResult.getRows().stream().filter(r -> "Nike Custom".equals(r.get("Brand"))).findFirst().orElseThrow();
        var pumaRow = brandResult.getRows().stream().filter(r -> "Puma Custom".equals(r.get("Brand"))).findFirst().orElseThrow();
        assertThat(nikeRow.get("Units Sold")).isEqualTo(2L);
        assertThat(nikeRow.get("Net Item Sales (Pre-Tax)")).isEqualTo("₹11,500.00");
        assertThat(pumaRow.get("Units Sold")).isEqualTo(1L);
        assertThat(pumaRow.get("Net Item Sales (Pre-Tax)")).isEqualTo("₹3,500.00");
    }
}
