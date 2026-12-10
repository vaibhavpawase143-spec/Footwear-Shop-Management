package com.footwear.saas;

import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.backup.entity.BackupPricingPlan;
import com.footwear.saas.modules.backup.entity.BackupRecord;
import com.footwear.saas.modules.backup.repository.BackupPricingPlanRepository;
import com.footwear.saas.modules.backup.repository.BackupRecordRepository;
import com.footwear.saas.modules.backup.repository.BackupSubscriptionRepository;
import com.footwear.saas.modules.backup.service.BackupEntitlementService;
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
import com.footwear.saas.modules.gst.entity.GstCreditDebitNote;
import com.footwear.saas.modules.gst.entity.GstCreditDebitNoteItem;
import com.footwear.saas.modules.gst.entity.GstInvoice;
import com.footwear.saas.modules.gst.entity.GstInvoiceItem;
import com.footwear.saas.modules.gst.entity.PurchaseGstEntry;
import com.footwear.saas.modules.gst.entity.PurchaseGstItem;
import com.footwear.saas.modules.gst.entity.ShopGstSetting;
import com.footwear.saas.modules.gst.repository.GstCreditDebitNoteItemRepository;
import com.footwear.saas.modules.gst.repository.GstCreditDebitNoteRepository;
import com.footwear.saas.modules.gst.repository.GstInvoiceItemRepository;
import com.footwear.saas.modules.gst.repository.GstInvoiceRepository;
import com.footwear.saas.modules.gst.repository.PurchaseGstEntryRepository;
import com.footwear.saas.modules.gst.repository.PurchaseGstItemRepository;
import com.footwear.saas.modules.gst.repository.ShopGstSettingRepository;
import com.footwear.saas.modules.inventory.entity.Inventory;
import com.footwear.saas.modules.inventory.entity.StockAdjustment;
import com.footwear.saas.modules.inventory.entity.StockAdjustmentItem;
import com.footwear.saas.modules.inventory.entity.StockMovement;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.inventory.repository.StockAdjustmentItemRepository;
import com.footwear.saas.modules.inventory.repository.StockAdjustmentRepository;
import com.footwear.saas.modules.inventory.repository.StockMovementRepository;
import com.footwear.saas.modules.license.entity.LicensePlan;
import com.footwear.saas.modules.license.entity.LicenseStatus;
import com.footwear.saas.modules.license.entity.TenantLicense;
import com.footwear.saas.modules.license.repository.LicensePlanRepository;
import com.footwear.saas.modules.license.repository.TenantLicenseRepository;
import com.footwear.saas.modules.maintenance.dto.HardResetRequestDto;
import com.footwear.saas.modules.maintenance.dto.HardResetResultDto;
import com.footwear.saas.modules.maintenance.entity.HardResetLog;
import com.footwear.saas.modules.maintenance.repository.HardResetLogRepository;
import com.footwear.saas.modules.maintenance.service.DataMaintenanceService;
import com.footwear.saas.modules.pos.entity.InvoiceDeliveryLog;
import com.footwear.saas.modules.pos.entity.Sale;
import com.footwear.saas.modules.pos.entity.SaleItem;
import com.footwear.saas.modules.pos.entity.SalePayment;
import com.footwear.saas.modules.pos.repository.InvoiceDeliveryLogRepository;
import com.footwear.saas.modules.pos.repository.SaleItemRepository;
import com.footwear.saas.modules.pos.repository.SalePaymentRepository;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.returns.entity.ProductReturn;
import com.footwear.saas.modules.returns.entity.ReturnItem;
import com.footwear.saas.modules.returns.repository.ExchangeItemRepository;
import com.footwear.saas.modules.returns.repository.ProductReturnRepository;
import com.footwear.saas.modules.returns.repository.ReturnItemRepository;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.multitenancy.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
public class Phase2HardResetIntegrationTest {

    private String TENANT_A;
    private String TENANT_B;
    private static final String OWNER_USERNAME = "shop_owner_reset";
    private static final String RAW_PASSWORD = "HardResetSecret@2026";

    @Autowired
    private DataMaintenanceService dataMaintenanceService;

    @Autowired
    private HardResetLogRepository hardResetLogRepository;

    @Autowired
    private BackupRecordRepository backupRecordRepository;

    @Autowired
    private BackupPricingPlanRepository planRepository;

    @Autowired
    private BackupEntitlementService entitlementService;

    @Autowired
    private BackupSubscriptionRepository subscriptionRepository;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private LicensePlanRepository licensePlanRepository;

    @Autowired
    private TenantLicenseRepository tenantLicenseRepository;

    @Autowired
    private ShopGstSettingRepository shopGstSettingRepository;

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
    private SaleRepository saleRepository;

    @Autowired
    private SaleItemRepository saleItemRepository;

    @Autowired
    private SalePaymentRepository salePaymentRepository;

    @Autowired
    private InvoiceDeliveryLogRepository deliveryLogRepository;

    @Autowired
    private ProductReturnRepository returnRepository;

    @Autowired
    private ReturnItemRepository returnItemRepository;

    @Autowired
    private ExchangeItemRepository exchangeItemRepository;

    @Autowired
    private GstInvoiceRepository gstInvoiceRepository;

    @Autowired
    private GstInvoiceItemRepository gstInvoiceItemRepository;

    @Autowired
    private GstCreditDebitNoteRepository gstCreditDebitNoteRepository;

    @Autowired
    private GstCreditDebitNoteItemRepository gstCreditDebitNoteItemRepository;

    @Autowired
    private PurchaseGstEntryRepository purchaseGstEntryRepository;

    @Autowired
    private PurchaseGstItemRepository purchaseGstItemRepository;

    private User ownerUser;
    private FootwearSizeSystem sizeSystem;

    @BeforeEach
    void setUp() {
        TENANT_A = "shop-reset-a-" + UUID.randomUUID().toString().substring(0, 8);
        TENANT_B = "shop-reset-b-" + UUID.randomUUID().toString().substring(0, 8);

        tenantRepository.save(Tenant.builder()
                .id(TENANT_A)
                .name("Reset Test Shop A")
                .subdomain("reset-a-" + UUID.randomUUID().toString().substring(0, 8))
                .status("ACTIVE")
                .build());

        tenantRepository.save(Tenant.builder()
                .id(TENANT_B)
                .name("Isolated Test Shop B")
                .subdomain("reset-b-" + UUID.randomUUID().toString().substring(0, 8))
                .status("ACTIVE")
                .build());

        Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").build()));

        ownerUser = userRepository.save(User.builder()
                .tenantId(TENANT_A)
                .username(OWNER_USERNAME)
                .email("owner_reset@shop.com")
                .passwordHash(passwordEncoder.encode(RAW_PASSWORD))
                .roles(Set.of(ownerRole))
                .isActive(true)
                .build());

        // License
        LicensePlan plan = licensePlanRepository.findByPlanCode("ENTERPRISE")
                .orElseGet(() -> licensePlanRepository.save(LicensePlan.builder()
                        .planCode("ENTERPRISE")
                        .planName("Enterprise Plan")
                        .durationMonths(12)
                        .price(BigDecimal.valueOf(4999))
                        .trialDays(7)
                        .isActive(true)
                        .build()));

        tenantLicenseRepository.save(TenantLicense.builder()
                .tenantId(TENANT_A)
                .licensePlan(plan)
                .licenseStatus(LicenseStatus.ACTIVE)
                .paidActivatedAt(Instant.now())
                .paidExpiresAt(Instant.now().plusSeconds(86400 * 365))
                .build());

        // Backup subscription for PRE_RESET backup
        BackupPricingPlan bkpPlan = planRepository.findByPlanCode("PRO")
                .orElseGet(() -> planRepository.save(BackupPricingPlan.builder()
                        .planCode("PRO")
                        .planName("Pro Plan")
                        .priceInr(BigDecimal.valueOf(999))
                        .billingCycle("MONTHLY")
                        .storageLimitBytes(104857600L)
                        .freeRestoresCount(5)
                        .build()));
        entitlementService.activateSubscription(TENANT_A, bkpPlan);
        entitlementService.activateSubscription(TENANT_B, bkpPlan);

        // Shop GST settings
        shopGstSettingRepository.save(ShopGstSetting.builder()
                .tenantId(TENANT_A)
                .gstin("27ABCDE1234F1Z5")
                .legalBusinessName("Reset Shop A Pvt Ltd")
                .tradeName("Reset Footwear")
                .stateCode("27")
                .stateName("Maharashtra")
                .isGstEnabled(true)
                .build());

        sizeSystem = sizeSystemRepository.findByCodeIgnoreCase("EU").orElse(null);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
        cleanTenantData(TENANT_A);
        cleanTenantData(TENANT_B);
        try {
            if (TENANT_A != null) tenantRepository.deleteById(TENANT_A);
        } catch (Exception ignored) {}
        try {
            if (TENANT_B != null) tenantRepository.deleteById(TENANT_B);
        } catch (Exception ignored) {}
    }

    private void cleanTenantData(String tId) {
        try {
            gstCreditDebitNoteItemRepository.deleteAll(gstCreditDebitNoteItemRepository.findByTenantId(tId));
            gstCreditDebitNoteRepository.deleteAll(gstCreditDebitNoteRepository.findByTenantIdOrderByCreatedAtDesc(tId));
            gstInvoiceItemRepository.deleteAll(gstInvoiceItemRepository.findByTenantId(tId));
            gstInvoiceRepository.deleteAll(gstInvoiceRepository.findByTenantIdOrderByCreatedAtDesc(tId));
            purchaseGstItemRepository.deleteAll(purchaseGstItemRepository.findByTenantId(tId));
            purchaseGstEntryRepository.deleteAll(purchaseGstEntryRepository.findByTenantIdOrderBySupplierInvoiceDateDesc(tId));
            exchangeItemRepository.deleteAll(exchangeItemRepository.findByTenantId(tId));
            returnItemRepository.deleteAll(returnItemRepository.findByTenantId(tId));
            returnRepository.deleteAll(returnRepository.findByTenantIdOrderByReturnDateDesc(tId));
            deliveryLogRepository.deleteAll(deliveryLogRepository.findAll().stream().filter(l -> tId.equals(l.getTenantId())).toList());
            salePaymentRepository.deleteAll(salePaymentRepository.findByTenantId(tId));
            saleItemRepository.deleteAll(saleItemRepository.findByTenantId(tId));
            saleRepository.deleteAll(saleRepository.findByTenantIdOrderByCreatedAtDesc(tId));
            stockAdjustmentItemRepository.deleteAll(stockAdjustmentItemRepository.findAll().stream().filter(i -> tId.equals(i.getTenantId())).toList());
            stockAdjustmentRepository.deleteAll(stockAdjustmentRepository.findAll().stream().filter(a -> tId.equals(a.getTenantId())).toList());
            stockMovementRepository.deleteAll(stockMovementRepository.findByTenantIdOrderByCreatedAtDesc(tId));
            inventoryRepository.deleteAll(inventoryRepository.findByTenantId(tId));
            variantRepository.deleteAll(variantRepository.findByTenantIdOrderByCreatedAtDesc(tId));
            productRepository.deleteAll(productRepository.findByTenantIdOrderByCreatedAtDesc(tId));
            categoryRepository.deleteAll(categoryRepository.findByTenantIdAndParentIsNullOrderByNameAsc(tId));
            brandRepository.deleteAll(brandRepository.findByTenantIdOrderByNameAsc(tId));
            userRepository.deleteAll(userRepository.findAll().stream().filter(u -> tId.equals(u.getTenantId())).toList());
            tenantLicenseRepository.deleteAll(tenantLicenseRepository.findAll().stream().filter(l -> tId.equals(l.getTenantId())).toList());
            subscriptionRepository.deleteAll(subscriptionRepository.findAll().stream().filter(s -> tId.equals(s.getTenantId())).toList());
            shopGstSettingRepository.deleteAll(shopGstSettingRepository.findByTenantId(tId).stream().toList());
            hardResetLogRepository.deleteAll(hardResetLogRepository.findByTenantIdOrderByCreatedAtDesc(tId));
            backupRecordRepository.deleteAll(backupRecordRepository.findByTenantIdOrderByCreatedAtDesc(tId));
        } catch (Exception ignored) {}
    }

    private void seedTenantBusinessData(String tId) {
        Brand brand = brandRepository.save(Brand.builder()
                .tenantId(tId)
                .name("Brand-" + tId)
                .code("BRD-" + UUID.randomUUID().toString().substring(0, 6))
                .isActive(true)
                .build());

        Category category = categoryRepository.save(Category.builder()
                .tenantId(tId)
                .name("Cat-" + tId)
                .code("CAT-" + UUID.randomUUID().toString().substring(0, 6))
                .isActive(true)
                .build());

        Product product = productRepository.save(Product.builder()
                .tenantId(tId)
                .name("Shoe-" + tId)
                .articleNumber("ART-" + tId)
                .brand(brand)
                .category(category)
                .build());

        ProductVariant variant = variantRepository.save(ProductVariant.builder()
                .tenantId(tId)
                .product(product)
                .sku("VAR-" + tId)
                .barcode("BAR-" + tId)
                .sizeSystem(sizeSystem)
                .sizeValue("42")
                .color("Red")
                .mrp(BigDecimal.valueOf(2999))
                .sellingPrice(BigDecimal.valueOf(2499))
                .build());

        inventoryRepository.save(Inventory.builder()
                .tenantId(tId)
                .variant(variant)
                .quantity(50)
                .lowStockThreshold(5)
                .build());

        stockMovementRepository.save(StockMovement.builder()
                .tenantId(tId)
                .variant(variant)
                .movementType("PURCHASE")
                .quantity(50)
                .balanceBefore(0)
                .balanceAfter(50)
                .reason("Initial Purchase")
                .referenceNumber("PO-001")
                .performedBy(OWNER_USERNAME)
                .build());

        StockAdjustment adjustment = stockAdjustmentRepository.save(StockAdjustment.builder()
                .tenantId(tId)
                .adjustmentNumber("ADJ-" + tId)
                .adjustmentType("CYCLE_COUNT")
                .reason("Yearly Audit")
                .status("COMPLETED")
                .performedBy(OWNER_USERNAME)
                .build());

        stockAdjustmentItemRepository.save(StockAdjustmentItem.builder()
                .tenantId(tId)
                .adjustment(adjustment)
                .variant(variant)
                .systemQuantity(50)
                .physicalQuantity(50)
                .differenceQuantity(0)
                .build());

        Sale sale = saleRepository.save(Sale.builder()
                .tenantId(tId)
                .saleNumber("INV-RESET-" + tId)
                .publicAccessToken(UUID.randomUUID().toString().replace("-", ""))
                .salesperson(ownerUser)
                .salespersonName(OWNER_USERNAME)
                .subtotal(BigDecimal.valueOf(2499))
                .grandTotal(BigDecimal.valueOf(2798.88))
                .paymentStatus("COMPLETED")
                .customerName("Test Customer")
                .customerPhone("9876543210")
                .build());

        SaleItem saleItem = saleItemRepository.save(SaleItem.builder()
                .tenantId(tId)
                .sale(sale)
                .variant(variant)
                .productName("Shoe-" + tId)
                .articleNumber("ART-" + tId)
                .sizeSystem("EU")
                .sizeValue("42")
                .color("Red")
                .sku("VAR-" + tId)
                .quantity(1)
                .unitPrice(BigDecimal.valueOf(2499))
                .mrp(BigDecimal.valueOf(2999))
                .itemTotal(BigDecimal.valueOf(2798.88))
                .build());

        salePaymentRepository.save(SalePayment.builder()
                .tenantId(tId)
                .sale(sale)
                .paymentMethod("CASH")
                .amount(BigDecimal.valueOf(2798.88))
                .build());

        deliveryLogRepository.save(InvoiceDeliveryLog.builder()
                .tenantId(tId)
                .sale(sale)
                .channel("WHATSAPP_LINK")
                .recipientPhone("+919876543210")
                .initiatedBy(OWNER_USERNAME)
                .status("DELIVERED")
                .build());

        ProductReturn productReturn = returnRepository.save(ProductReturn.builder()
                .tenantId(tId)
                .sale(sale)
                .originalSaleNumber(sale.getSaleNumber())
                .returnNumber("RET-" + tId)
                .returnType("RETURN")
                .totalReturnAmount(BigDecimal.valueOf(500))
                .netRefundAmount(BigDecimal.valueOf(500))
                .refundPaymentMethod("CASH")
                .reason("Size too small")
                .processedBy(ownerUser)
                .processedByName(OWNER_USERNAME)
                .build());

        returnItemRepository.save(ReturnItem.builder()
                .tenantId(tId)
                .productReturn(productReturn)
                .saleItem(saleItem)
                .returnedVariant(variant)
                .productName("Shoe-" + tId)
                .articleNumber("ART-" + tId)
                .sizeSystem("EU")
                .sizeValue("42")
                .color("Red")
                .sku("VAR-" + tId)
                .quantity(1)
                .unitPrice(BigDecimal.valueOf(500))
                .totalRefundAmount(BigDecimal.valueOf(500))
                .itemCondition("RESALABLE")
                .build());

        // CRITICAL: GST Invoice with ON DELETE RESTRICT referencing sale
        GstInvoice gstInvoice = gstInvoiceRepository.save(GstInvoice.builder()
                .tenantId(tId)
                .sale(sale) // <--- CRITICAL ON DELETE RESTRICT FK REFERENCE!
                .invoiceNumber("TAX-2026-" + tId)
                .invoiceType("TAX_INVOICE")
                .financialYear("2026-27")
                .sellerGstin("27ABCDE1234F1Z5")
                .sellerLegalName("Reset Shop A Pvt Ltd")
                .sellerStateCode("27")
                .sellerStateName("Maharashtra")
                .buyerName("Test Customer")
                .placeOfSupplyStateCode("27")
                .supplyType("INTRA_STATE")
                .taxCalculationMode("EXCLUSIVE")
                .totalTaxableValue(BigDecimal.valueOf(2499))
                .totalCgstAmount(BigDecimal.valueOf(149.94))
                .totalSgstAmount(BigDecimal.valueOf(149.94))
                .totalTaxAmount(BigDecimal.valueOf(299.88))
                .grandTotal(BigDecimal.valueOf(2798.88))
                .isCancelled(false)
                .build());

        gstInvoiceItemRepository.save(GstInvoiceItem.builder()
                .tenantId(tId)
                .gstInvoice(gstInvoice)
                .saleItem(saleItem)
                .hsnCode("6403")
                .productName("Shoe-" + tId)
                .articleNumber("ART-" + tId)
                .sizeValue("42")
                .color("Red")
                .quantity(1)
                .unitPrice(BigDecimal.valueOf(2499))
                .mrp(BigDecimal.valueOf(2999))
                .taxableValue(BigDecimal.valueOf(2499))
                .gstRate(BigDecimal.valueOf(12.0))
                .cgstAmount(BigDecimal.valueOf(149.94))
                .sgstAmount(BigDecimal.valueOf(149.94))
                .itemTotal(BigDecimal.valueOf(2798.88))
                .build());

        GstCreditDebitNote cdn = gstCreditDebitNoteRepository.save(GstCreditDebitNote.builder()
                .tenantId(tId)
                .originalGstInvoice(gstInvoice) // <--- CRITICAL ON DELETE RESTRICT FK REFERENCE!
                .noteNumber("CDN-2026-" + tId)
                .noteType("CREDIT_NOTE")
                .financialYear("2026-27")
                .originalInvoiceNumber(gstInvoice.getInvoiceNumber())
                .originalInvoiceDate(Instant.now())
                .reason("SALES_RETURN")
                .placeOfSupplyStateCode("27")
                .supplyType("INTRA_STATE")
                .totalTaxableValue(BigDecimal.valueOf(500))
                .cgstAdjustment(BigDecimal.valueOf(30))
                .sgstAdjustment(BigDecimal.valueOf(30))
                .totalAdjustmentAmount(BigDecimal.valueOf(560))
                .issuedBy(OWNER_USERNAME)
                .build());

        gstCreditDebitNoteItemRepository.save(GstCreditDebitNoteItem.builder()
                .tenantId(tId)
                .note(cdn)
                .hsnCode("6403")
                .productName("Shoe-" + tId)
                .quantity(1)
                .taxableValue(BigDecimal.valueOf(500))
                .gstRate(BigDecimal.valueOf(12.0))
                .cgstAmount(BigDecimal.valueOf(30))
                .sgstAmount(BigDecimal.valueOf(30))
                .totalItemAdjustment(BigDecimal.valueOf(560))
                .build());

        PurchaseGstEntry purchase = purchaseGstEntryRepository.save(PurchaseGstEntry.builder()
                .tenantId(tId)
                .purchaseNumber("PUR-" + tId)
                .supplierGstin("27SUPPLIER1234F")
                .supplierName("Supplier Co")
                .supplierInvoiceNumber("SUP-INV-" + tId)
                .supplierInvoiceDate(LocalDate.now())
                .placeOfSupplyStateCode("27")
                .totalTaxableValue(BigDecimal.valueOf(1400))
                .totalCgst(BigDecimal.valueOf(84))
                .totalSgst(BigDecimal.valueOf(84))
                .totalIgst(BigDecimal.ZERO)
                .totalInvoiceAmount(BigDecimal.valueOf(1568))
                .itcEligibility("ELIGIBLE")
                .build());

        purchaseGstItemRepository.save(PurchaseGstItem.builder()
                .tenantId(tId)
                .purchaseEntry(purchase)
                .hsnCode("6403")
                .itemDescription("Raw Material Shoe")
                .quantity(1)
                .taxableValue(BigDecimal.valueOf(1400))
                .gstRate(BigDecimal.valueOf(12.0))
                .cgstAmount(BigDecimal.valueOf(84))
                .sgstAmount(BigDecimal.valueOf(84))
                .totalItemAmount(BigDecimal.valueOf(1568))
                .build());
    }

    @Test
    @DisplayName("Verify Full Hard Reset with GST Invoices & ON DELETE RESTRICT FK Purges Cleanly")
    void testHardResetWithGstInvoicesAndSalesSuccessful() {
        // Arrange
        seedTenantBusinessData(TENANT_A);
        seedTenantBusinessData(TENANT_B);

        // Verify initial state
        assertThat(saleRepository.findByTenantIdOrderByCreatedAtDesc(TENANT_A)).hasSize(1);
        assertThat(gstInvoiceRepository.findByTenantIdOrderByCreatedAtDesc(TENANT_A)).hasSize(1);
        assertThat(gstCreditDebitNoteRepository.findByTenantIdOrderByCreatedAtDesc(TENANT_A)).hasSize(1);
        assertThat(purchaseGstEntryRepository.findByTenantIdOrderBySupplierInvoiceDateDesc(TENANT_A)).hasSize(1);

        HardResetRequestDto request = HardResetRequestDto.builder()
                .confirmationPhrase(DataMaintenanceService.REQUIRED_CONFIRMATION_PHRASE)
                .password(RAW_PASSWORD)
                .build();

        // Act - This was the critical failure point where ON DELETE RESTRICT on gst_invoices.sale_id crashed
        HardResetResultDto result = dataMaintenanceService.executeHardReset(TENANT_A, OWNER_USERNAME, request);

        // Assert Execution Result
        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo("COMPLETED");
        assertThat(result.getPreResetBackupNumber()).isNotNull();
        assertThat(result.isWizardReady()).isTrue();
        assertThat(result.getDeletedSummary()).contains("Purged 1 sales, 1 products, 1 GST invoices");

        // Assert Tenant A Transactional & Business Data is Completely Purged
        assertThat(saleRepository.findByTenantIdOrderByCreatedAtDesc(TENANT_A)).isEmpty();
        assertThat(saleItemRepository.findByTenantId(TENANT_A)).isEmpty();
        assertThat(salePaymentRepository.findByTenantId(TENANT_A)).isEmpty();
        assertThat(returnRepository.findByTenantIdOrderByReturnDateDesc(TENANT_A)).isEmpty();
        assertThat(returnItemRepository.findByTenantId(TENANT_A)).isEmpty();
        assertThat(exchangeItemRepository.findByTenantId(TENANT_A)).isEmpty();
        assertThat(gstInvoiceRepository.findByTenantIdOrderByCreatedAtDesc(TENANT_A)).isEmpty();
        assertThat(gstInvoiceItemRepository.findByTenantId(TENANT_A)).isEmpty();
        assertThat(gstCreditDebitNoteRepository.findByTenantIdOrderByCreatedAtDesc(TENANT_A)).isEmpty();
        assertThat(gstCreditDebitNoteItemRepository.findByTenantId(TENANT_A)).isEmpty();
        assertThat(purchaseGstEntryRepository.findByTenantIdOrderBySupplierInvoiceDateDesc(TENANT_A)).isEmpty();
        assertThat(purchaseGstItemRepository.findByTenantId(TENANT_A)).isEmpty();
        assertThat(productRepository.findByTenantIdOrderByCreatedAtDesc(TENANT_A)).isEmpty();
        assertThat(variantRepository.findByTenantIdOrderByCreatedAtDesc(TENANT_A)).isEmpty();
        assertThat(inventoryRepository.findByTenantId(TENANT_A)).isEmpty();
        assertThat(stockMovementRepository.findByTenantIdOrderByCreatedAtDesc(TENANT_A)).isEmpty();

        // Assert Protected Tenant Data is PRESERVED
        assertThat(tenantRepository.findById(TENANT_A)).isPresent();
        assertThat(userRepository.findByTenantIdAndUsername(TENANT_A, OWNER_USERNAME)).isPresent();
        assertThat(tenantLicenseRepository.findByTenantId(TENANT_A)).isPresent();
        assertThat(shopGstSettingRepository.findByTenantId(TENANT_A)).isPresent();
        assertThat(brandRepository.findByTenantIdOrderByNameAsc(TENANT_A)).hasSize(1);
        assertThat(categoryRepository.findByTenantIdAndParentIsNullOrderByNameAsc(TENANT_A)).hasSize(1);

        // Assert Pre-Reset Backup was safely registered
        List<BackupRecord> backups = backupRecordRepository.findByTenantIdOrderByCreatedAtDesc(TENANT_A);
        assertThat(backups).isNotEmpty();
        assertThat(backups.get(0).getBackupType()).isEqualTo("PRE_RESET");

        // Assert HardResetLog audit entry was recorded
        List<HardResetLog> resetLogs = hardResetLogRepository.findByTenantIdOrderByCreatedAtDesc(TENANT_A);
        assertThat(resetLogs).hasSize(1);
        assertThat(resetLogs.get(0).getStatus()).isEqualTo("COMPLETED");
        assertThat(resetLogs.get(0).getInitiatedBy()).isEqualTo(OWNER_USERNAME);

        // Assert STRICT MULTI-TENANT ISOLATION: Tenant B is completely unaffected!
        assertThat(saleRepository.findByTenantIdOrderByCreatedAtDesc(TENANT_B)).hasSize(1);
        assertThat(gstInvoiceRepository.findByTenantIdOrderByCreatedAtDesc(TENANT_B)).hasSize(1);
        assertThat(productRepository.findByTenantIdOrderByCreatedAtDesc(TENANT_B)).hasSize(1);
    }

    @Test
    @DisplayName("Verify Hard Reset is Blocked When Incorrect Confirmation Phrase is Supplied")
    void testHardResetRejectsInvalidConfirmationPhrase() {
        seedTenantBusinessData(TENANT_A);

        HardResetRequestDto badPhraseRequest = HardResetRequestDto.builder()
                .confirmationPhrase("PLEASE RESET EVERYTHING NOW")
                .password(RAW_PASSWORD)
                .build();

        assertThatThrownBy(() -> dataMaintenanceService.executeHardReset(TENANT_A, OWNER_USERNAME, badPhraseRequest))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("DELETE MY SHOP DATA");

        // Verify zero records were deleted
        assertThat(saleRepository.findByTenantIdOrderByCreatedAtDesc(TENANT_A)).hasSize(1);
        assertThat(gstInvoiceRepository.findByTenantIdOrderByCreatedAtDesc(TENANT_A)).hasSize(1);
        assertThat(productRepository.findByTenantIdOrderByCreatedAtDesc(TENANT_A)).hasSize(1);
    }

    @Test
    @DisplayName("Verify Hard Reset is Blocked When Incorrect Password is Provided")
    void testHardResetRejectsInvalidPassword() {
        seedTenantBusinessData(TENANT_A);

        HardResetRequestDto badPasswordRequest = HardResetRequestDto.builder()
                .confirmationPhrase(DataMaintenanceService.REQUIRED_CONFIRMATION_PHRASE)
                .password("CompletelyWrongPassword!#%")
                .build();

        assertThatThrownBy(() -> dataMaintenanceService.executeHardReset(TENANT_A, OWNER_USERNAME, badPasswordRequest))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Authentication failed: Incorrect password");

        // Verify zero records were deleted
        assertThat(saleRepository.findByTenantIdOrderByCreatedAtDesc(TENANT_A)).hasSize(1);
        assertThat(gstInvoiceRepository.findByTenantIdOrderByCreatedAtDesc(TENANT_A)).hasSize(1);
        assertThat(productRepository.findByTenantIdOrderByCreatedAtDesc(TENANT_A)).hasSize(1);
    }
}
