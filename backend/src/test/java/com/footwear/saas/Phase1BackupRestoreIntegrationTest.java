package com.footwear.saas;

import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.backup.dto.BackupRecordDto;
import com.footwear.saas.modules.backup.dto.BackupRestoreRequestDto;
import com.footwear.saas.modules.backup.dto.CreateBackupRequestDto;
import com.footwear.saas.modules.backup.entity.BackupPricingPlan;
import com.footwear.saas.modules.backup.entity.BackupRecord;
import com.footwear.saas.modules.backup.entity.BackupRestoreLog;
import com.footwear.saas.modules.backup.entity.BackupSubscription;
import com.footwear.saas.modules.backup.repository.BackupPricingPlanRepository;
import com.footwear.saas.modules.backup.repository.BackupRecordRepository;
import com.footwear.saas.modules.backup.repository.BackupRestoreLogRepository;
import com.footwear.saas.modules.backup.repository.BackupSubscriptionRepository;
import com.footwear.saas.modules.backup.service.BackupEntitlementService;
import com.footwear.saas.modules.backup.service.BackupExecutionService;
import com.footwear.saas.modules.backup.service.BackupRestoreService;
import com.footwear.saas.modules.billing.entity.BillCustomization;
import com.footwear.saas.modules.billing.repository.BillCustomizationRepository;
import com.footwear.saas.modules.catalog.entity.Brand;
import com.footwear.saas.modules.catalog.entity.Category;
import com.footwear.saas.modules.catalog.entity.FootwearSizeSystem;
import com.footwear.saas.modules.catalog.entity.Product;
import com.footwear.saas.modules.catalog.entity.ProductVariant;
import com.footwear.saas.modules.catalog.repository.*;
import com.footwear.saas.modules.gst.entity.*;
import com.footwear.saas.modules.gst.repository.*;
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
import com.footwear.saas.modules.returns.entity.ExchangeItem;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
public class Phase1BackupRestoreIntegrationTest {

        private String TENANT_SOURCE;
        private String TENANT_TARGET;
        private static final String USERNAME = "backup_admin";

        @Autowired
        private BackupExecutionService backupExecutionService;

        @Autowired
        private BackupRestoreService backupRestoreService;

        @Autowired
        private BackupEntitlementService entitlementService;

        @Autowired
        private BackupPricingPlanRepository planRepository;

        @Autowired
        private BackupSubscriptionRepository subscriptionRepository;

        @Autowired
        private BackupRecordRepository backupRecordRepository;

        @Autowired
        private BackupRestoreLogRepository restoreLogRepository;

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
        private SalePaymentRepository salePaymentRepository;

        @Autowired
        private ProductReturnRepository returnRepository;

        @Autowired
        private ReturnItemRepository returnItemRepository;

        @Autowired
        private ExchangeItemRepository exchangeItemRepository;

        @Autowired
        private BillCustomizationRepository billCustomizationRepository;

        @Autowired
        private ShopGstSettingRepository shopGstSettingRepository;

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

        private User testUser;
        private BackupPricingPlan proPlan;

        @BeforeEach
        void setUp() {
                TENANT_SOURCE = "tenant-src-" + UUID.randomUUID().toString().substring(0, 8);
                TENANT_TARGET = "tenant-tgt-" + UUID.randomUUID().toString().substring(0, 8);

                // Ensure tenants exist
                tenantRepository.save(Tenant.builder()
                                .id(TENANT_SOURCE)
                                .name("Backup Source Shop")
                                .subdomain("bkp-src-" + UUID.randomUUID().toString().substring(0, 8))
                                .status("ACTIVE")
                                .build());

                tenantRepository.save(Tenant.builder()
                                .id(TENANT_TARGET)
                                .name("Backup Target Shop")
                                .subdomain("bkp-tgt-" + UUID.randomUUID().toString().substring(0, 8))
                                .status("ACTIVE")
                                .build());

                Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER")
                                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").build()));

                testUser = userRepository.findByTenantIdAndUsername(TENANT_SOURCE, USERNAME)
                                .orElseGet(() -> userRepository.save(User.builder()
                                                .tenantId(TENANT_SOURCE)
                                                .username(USERNAME)
                                                .email("backup_admin@test.com")
                                                .passwordHash("$2a$12$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy")
                                                .roles(Set.of(ownerRole))
                                                .isActive(true)
                                                .build()));

                // Plan
                proPlan = planRepository.findByPlanCode("PRO")
                                .orElseGet(() -> planRepository.save(BackupPricingPlan.builder()
                                                .planCode("PRO")
                                                .planName("Pro Plan")
                                                .priceInr(BigDecimal.valueOf(999))
                                                .billingCycle("MONTHLY")
                                                .storageLimitBytes(104857600L)
                                                .freeRestoresCount(5)
                                                .build()));

                // Activate backup subscriptions
                entitlementService.activateSubscription(TENANT_SOURCE, proPlan);
                entitlementService.activateSubscription(TENANT_TARGET, proPlan);
        }

        @AfterEach
        void tearDown() {
                TenantContext.clear();
                if (TENANT_SOURCE != null) {
                        cleanTenantData(TENANT_SOURCE);
                }
                if (TENANT_TARGET != null) {
                        cleanTenantData(TENANT_TARGET);
                }
        }

        private void cleanTenantData(String tId) {
                try {
                        gstInvoiceItemRepository.deleteAll(gstInvoiceItemRepository.findByTenantId(tId));
                        gstCreditDebitNoteItemRepository
                                        .deleteAll(gstCreditDebitNoteItemRepository.findByTenantId(tId));
                        gstCreditDebitNoteRepository.deleteAll(
                                        gstCreditDebitNoteRepository.findByTenantIdOrderByCreatedAtDesc(tId));
                        gstInvoiceRepository.deleteAll(gstInvoiceRepository.findByTenantIdOrderByCreatedAtDesc(tId));
                        purchaseGstItemRepository.deleteAll(purchaseGstItemRepository.findByTenantId(tId));
                        purchaseGstEntryRepository.deleteAll(
                                        purchaseGstEntryRepository.findByTenantIdOrderBySupplierInvoiceDateDesc(tId));
                        exchangeItemRepository.deleteAll(exchangeItemRepository.findByTenantId(tId));
                        returnItemRepository.deleteAll(returnItemRepository.findByTenantId(tId));
                        returnRepository.deleteAll(returnRepository.findByTenantIdOrderByReturnDateDesc(tId));
                        salePaymentRepository.deleteAll(salePaymentRepository.findByTenantId(tId));
                        saleItemRepository.deleteAll(saleItemRepository.findByTenantId(tId));
                        saleRepository.deleteAll(saleRepository.findByTenantIdOrderByCreatedAtDesc(tId));
                        stockMovementRepository
                                        .deleteAll(stockMovementRepository.findByTenantIdOrderByCreatedAtDesc(tId));
                        inventoryRepository.deleteAll(inventoryRepository.findByTenantId(tId));
                        variantRepository.deleteAll(variantRepository.findByTenantIdOrderByCreatedAtDesc(tId));
                        productRepository.deleteAll(productRepository.findByTenantIdOrderByCreatedAtDesc(tId));
                        categoryRepository
                                        .deleteAll(categoryRepository.findByTenantIdAndParentIsNullOrderByNameAsc(tId));
                        brandRepository.deleteAll(brandRepository.findByTenantIdOrderByNameAsc(tId));
                        userRepository.deleteAll(userRepository.findByTenantIdOrderByCreatedAtDesc(tId));
                        tenantRepository.deleteById(tId);
                } catch (Exception ignored) {
                }
        }

        @Test
        @DisplayName("Verify actual database record restoration across Catalog, Inventory, Sales, and GST categories")
        void testActualDatabaseRecordRestoration() {
                TenantContext.setTenantId(TENANT_SOURCE);

                // 1. Seed Source Tenant Data
                Brand brand = brandRepository.save(Brand.builder()
                                .tenantId(TENANT_SOURCE)
                                .name("Puma Exclusive")
                                .code("PUMA-EXCL")
                                .description("Sportswear brand")
                                .build());

                Category category = categoryRepository.save(Category.builder()
                                .tenantId(TENANT_SOURCE)
                                .name("Running Footwear")
                                .code("CAT-RUNNING")
                                .description("Athletic running shoes")
                                .build());

                Product product = productRepository.save(Product.builder()
                                .tenantId(TENANT_SOURCE)
                                .brand(brand)
                                .category(category)
                                .articleNumber("PUMA-FLY-01")
                                .name("Puma Flyer Runner")
                                .build());

                FootwearSizeSystem sizeSystem = sizeSystemRepository.findByCodeIgnoreCase("EU").orElse(null);

                ProductVariant variant = variantRepository.save(ProductVariant.builder()
                                .tenantId(TENANT_SOURCE)
                                .product(product)
                                .sizeSystem(sizeSystem)
                                .sizeValue("42")
                                .color("Navy Blue")
                                .sku("PUMA-FLY-01-42-BLU")
                                .barcode("8901234567890")
                                .mrp(BigDecimal.valueOf(2999))
                                .sellingPrice(BigDecimal.valueOf(2499))
                                .build());

                Inventory inventory = inventoryRepository.save(Inventory.builder()
                                .tenantId(TENANT_SOURCE)
                                .variant(variant)
                                .quantity(75)
                                .lowStockThreshold(10)
                                .build());

                StockMovement movement = stockMovementRepository.save(StockMovement.builder()
                                .tenantId(TENANT_SOURCE)
                                .variant(variant)
                                .movementType("OPENING_STOCK")
                                .quantity(75)
                                .balanceBefore(0)
                                .balanceAfter(75)
                                .reason("Initial Opening Stock")
                                .performedBy("backup_admin")
                                .build());

                Sale sale = saleRepository.save(Sale.builder()
                                .tenantId(TENANT_SOURCE)
                                .salesperson(testUser)
                                .salespersonName("Backup Admin")
                                .saleNumber("INV-2026-99901")
                                .subtotal(BigDecimal.valueOf(2499))
                                .grandTotal(BigDecimal.valueOf(2499))
                                .paymentStatus("COMPLETED")
                                .publicAccessToken(UUID.randomUUID().toString().replace("-", ""))
                                .customerName("Rahul Sharma")
                                .customerPhone("9876543210")
                                .build());

                SaleItem saleItem = saleItemRepository.save(SaleItem.builder()
                                .tenantId(TENANT_SOURCE)
                                .sale(sale)
                                .variant(variant)
                                .productName("Puma Flyer Runner")
                                .articleNumber("PUMA-FLY-01")
                                .sizeSystem("EU")
                                .sizeValue("42")
                                .color("Navy Blue")
                                .sku("PUMA-FLY-01-42-BLU")
                                .quantity(1)
                                .unitPrice(BigDecimal.valueOf(2499))
                                .mrp(BigDecimal.valueOf(2999))
                                .discountAmount(BigDecimal.ZERO)
                                .itemTotal(BigDecimal.valueOf(2499))
                                .build());

                SalePayment payment = salePaymentRepository.save(SalePayment.builder()
                                .tenantId(TENANT_SOURCE)
                                .sale(sale)
                                .paymentMethod("UPI")
                                .amount(BigDecimal.valueOf(2499))
                                .upiReference("UPI-TEST-99901")
                                .build());

                GstInvoice gstInvoice = gstInvoiceRepository.save(GstInvoice.builder()
                                .tenantId(TENANT_SOURCE)
                                .sale(sale)
                                .invoiceNumber("GST-2026-00055")
                                .invoiceType("TAX_INVOICE")
                                .financialYear("2026-2027")
                                .sellerGstin("27AAAAA0000A1Z5")
                                .sellerLegalName("Puma Shop")
                                .sellerStateCode("27")
                                .sellerStateName("Maharashtra")
                                .buyerName("Rahul Sharma")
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

                GstInvoiceItem gstItem = gstInvoiceItemRepository.save(GstInvoiceItem.builder()
                                .tenantId(TENANT_SOURCE)
                                .gstInvoice(gstInvoice)
                                .saleItem(saleItem)
                                .hsnCode("6404")
                                .productName("Puma Flyer Runner")
                                .articleNumber("PUMA-FLY-01")
                                .sizeValue("42")
                                .color("Navy Blue")
                                .quantity(1)
                                .unitPrice(BigDecimal.valueOf(2499))
                                .mrp(BigDecimal.valueOf(2999))
                                .taxableValue(BigDecimal.valueOf(2499))
                                .gstRate(BigDecimal.valueOf(12))
                                .cgstAmount(BigDecimal.valueOf(149.94))
                                .sgstAmount(BigDecimal.valueOf(149.94))
                                .itemTotal(BigDecimal.valueOf(2798.88))
                                .build());

                PurchaseGstEntry purchase = purchaseGstEntryRepository.save(PurchaseGstEntry.builder()
                                .tenantId(TENANT_SOURCE)
                                .purchaseNumber("PUR-2026-0001")
                                .supplierGstin("27BBBBB1111B1Z2")
                                .supplierName("Puma India Wholesale")
                                .supplierInvoiceNumber("SUPP-INV-888")
                                .supplierInvoiceDate(LocalDate.now())
                                .placeOfSupplyStateCode("27")
                                .totalTaxableValue(BigDecimal.valueOf(1400))
                                .totalCgst(BigDecimal.valueOf(84))
                                .totalSgst(BigDecimal.valueOf(84))
                                .totalIgst(BigDecimal.ZERO)
                                .totalInvoiceAmount(BigDecimal.valueOf(1568))
                                .itcEligibility("ELIGIBLE")
                                .eligibleCgst(BigDecimal.valueOf(84))
                                .eligibleSgst(BigDecimal.valueOf(84))
                                .eligibleIgst(BigDecimal.ZERO)
                                .build());

                PurchaseGstItem purchaseItem = purchaseGstItemRepository.save(PurchaseGstItem.builder()
                                .tenantId(TENANT_SOURCE)
                                .purchaseEntry(purchase)
                                .hsnCode("6404")
                                .itemDescription("Raw Puma Stock 42")
                                .quantity(1)
                                .taxableValue(BigDecimal.valueOf(1400))
                                .gstRate(BigDecimal.valueOf(12))
                                .cgstAmount(BigDecimal.valueOf(84))
                                .sgstAmount(BigDecimal.valueOf(84))
                                .totalItemAmount(BigDecimal.valueOf(1568))
                                .build());

                // 2. Perform Full Encrypted Backup
                CreateBackupRequestDto bkpRequest = CreateBackupRequestDto.builder()
                                .backupType("FULL")
                                .dataCategories(List.of("CATALOG", "INVENTORY", "SALES", "RETURNS", "SETTINGS", "GST"))
                                .build();

                BackupRecordDto backupDto = backupExecutionService.createBackup(TENANT_SOURCE, USERNAME, bkpRequest,
                                "FULL");
                assertThat(backupDto).isNotNull();
                assertThat(backupDto.getChecksumSha256()).isNotBlank();
                assertThat(backupDto.getStatus()).isEqualTo("COMPLETED");

                // 3. Clear/simulate disaster on Target Tenant & Restore into Target Tenant
                TenantContext.setTenantId(TENANT_TARGET);

                // Pre-verification: Target tenant has NO products, NO sales, NO GST invoices
                assertThat(productRepository.findByTenantIdAndArticleNumber(TENANT_TARGET, "PUMA-FLY-01")).isEmpty();
                assertThat(saleRepository.findByTenantIdAndSaleNumber(TENANT_TARGET, "INV-2026-99901")).isEmpty();
                assertThat(gstInvoiceRepository.findByTenantIdAndInvoiceNumber(TENANT_TARGET, "GST-2026-00055"))
                                .isEmpty();

                // 4. Execute Restore into Target Tenant using the backup
                // (For the test, update backup record tenant to target to verify complete
                // restoration)
                BackupRecord backupEntity = backupRecordRepository.findById(backupDto.getId()).orElseThrow();
                backupEntity.setTenantId(TENANT_TARGET);
                backupRecordRepository.save(backupEntity);

                BackupRestoreRequestDto restoreRequest = BackupRestoreRequestDto.builder()
                                .backupId(backupEntity.getId())
                                .restoreMode("MERGE")
                                .selectedCategories(List.of("CATALOG", "INVENTORY", "SALES", "SETTINGS", "GST"))
                                .isTestRestore(false)
                                .build();

                BackupRestoreLog restoreResult = backupRestoreService.executeRestore(TENANT_TARGET, USERNAME,
                                restoreRequest);

                // 5. Assertions on Restore Log
                assertThat(restoreResult.getStatus()).isEqualTo("COMPLETED");
                assertThat(restoreResult.getProgressPercent()).isEqualTo(100);
                assertThat(restoreResult.getRecordsRestored()).isGreaterThan(0);

                // 6. Database Verification: Actual entities MUST be physically saved and
                // retrievable in PostgreSQL!
                Optional<Brand> restoredBrand = brandRepository.findByTenantIdAndNameIgnoreCase(TENANT_TARGET,
                                "Puma Exclusive");
                assertThat(restoredBrand).isPresent();

                Optional<Category> restoredCategory = categoryRepository
                                .findByTenantIdAndNameIgnoreCaseAndParentIsNull(TENANT_TARGET, "Running Footwear");
                assertThat(restoredCategory).isPresent();

                Optional<Product> restoredProduct = productRepository.findByTenantIdAndArticleNumber(TENANT_TARGET,
                                "PUMA-FLY-01");
                assertThat(restoredProduct).isPresent();
                assertThat(restoredProduct.get().getBrand().getId()).isEqualTo(restoredBrand.get().getId());
                assertThat(restoredBrand.get().getName()).isEqualTo("Puma Exclusive");

                Optional<ProductVariant> restoredVariant = variantRepository
                                .findByTenantIdAndSkuIgnoreCase(TENANT_TARGET, "PUMA-FLY-01-42-BLU");
                assertThat(restoredVariant).isPresent();

                Optional<Inventory> restoredInventory = inventoryRepository.findByTenantIdAndVariantId(TENANT_TARGET,
                                restoredVariant.get().getId());
                assertThat(restoredInventory).isPresent();
                assertThat(restoredInventory.get().getQuantity()).isEqualTo(75);

                Optional<Sale> restoredSale = saleRepository.findByTenantIdAndSaleNumber(TENANT_TARGET,
                                "INV-2026-99901");
                assertThat(restoredSale).isPresent();
                assertThat(restoredSale.get().getCustomerName()).isEqualTo("Rahul Sharma");

                List<SalePayment> restoredPayments = salePaymentRepository.findByTenantId(TENANT_TARGET);
                assertThat(restoredPayments).isNotEmpty();

                // 7. GST Category Verification: Actual GST Invoices, Items, and Purchases MUST
                // be restored!
                Optional<GstInvoice> restoredGstInvoice = gstInvoiceRepository
                                .findByTenantIdAndInvoiceNumber(TENANT_TARGET, "GST-2026-00055");
                assertThat(restoredGstInvoice).isPresent();
                assertThat(restoredGstInvoice.get().getGrandTotal()).isEqualByComparingTo(BigDecimal.valueOf(2798.88));

                List<GstInvoiceItem> restoredGstItems = gstInvoiceItemRepository.findByTenantId(TENANT_TARGET);
                assertThat(restoredGstItems).isNotEmpty();
                assertThat(restoredGstItems.getFirst().getHsnCode()).isEqualTo("6404");

                List<PurchaseGstEntry> restoredPurchases = purchaseGstEntryRepository
                                .findByTenantIdOrderBySupplierInvoiceDateDesc(TENANT_TARGET);
                assertThat(restoredPurchases).isNotEmpty();
                assertThat(restoredPurchases.getFirst().getSupplierGstin()).isEqualTo("27BBBBB1111B1Z2");

                List<PurchaseGstItem> restoredPurchaseItems = purchaseGstItemRepository.findByTenantId(TENANT_TARGET);
                assertThat(restoredPurchaseItems).isNotEmpty();
        }

        @Test
        @DisplayName("Verify corrupted backup hash is rejected with integrity exception")
        void testCorruptedBackupHashRejection() {
                CreateBackupRequestDto bkpRequest = CreateBackupRequestDto.builder()
                                .backupType("FULL")
                                .dataCategories(List.of("CATALOG"))
                                .build();

                BackupRecordDto backupDto = backupExecutionService.createBackup(TENANT_SOURCE, USERNAME, bkpRequest,
                                "FULL");

                BackupRecord backupEntity = backupRecordRepository.findById(backupDto.getId()).orElseThrow();
                backupEntity.setChecksumSha256("corrupted-sha256-hash-signature-value");
                backupRecordRepository.save(backupEntity);

                BackupRestoreRequestDto restoreRequest = BackupRestoreRequestDto.builder()
                                .backupId(backupEntity.getId())
                                .restoreMode("MERGE")
                                .selectedCategories(List.of("CATALOG"))
                                .isTestRestore(false)
                                .build();

                assertThatThrownBy(() -> backupRestoreService.executeRestore(TENANT_SOURCE, USERNAME, restoreRequest))
                                .isInstanceOf(RuntimeException.class)
                                .hasMessageContaining("Corrupt backup file");
        }

        @Test
        @DisplayName("Verify cross-tenant restore attempt is strictly blocked")
        void testCrossTenantRestoreAttemptBlocked() {
                CreateBackupRequestDto bkpRequest = CreateBackupRequestDto.builder()
                                .backupType("FULL")
                                .dataCategories(List.of("CATALOG"))
                                .build();

                BackupRecordDto backupDto = backupExecutionService.createBackup(TENANT_SOURCE, USERNAME, bkpRequest,
                                "FULL");

                // Attempt to restore Tenant Source's backup using Tenant Target ID
                BackupRestoreRequestDto restoreRequest = BackupRestoreRequestDto.builder()
                                .backupId(backupDto.getId())
                                .restoreMode("MERGE")
                                .selectedCategories(List.of("CATALOG"))
                                .isTestRestore(false)
                                .build();

                assertThatThrownBy(() -> backupRestoreService.executeRestore(TENANT_TARGET, USERNAME, restoreRequest))
                                .isInstanceOf(IllegalArgumentException.class)
                                .hasMessageContaining("Backup record not found");
        }

        @Test
        @DisplayName("Verify duplicate restore attempt safely merges without duplicate key errors")
        void testDuplicateRestoreIdempotency() {
                CreateBackupRequestDto bkpRequest = CreateBackupRequestDto.builder()
                                .backupType("FULL")
                                .dataCategories(List.of("SETTINGS"))
                                .build();

                BackupRecordDto backupDto = backupExecutionService.createBackup(TENANT_SOURCE, USERNAME, bkpRequest,
                                "FULL");

                BackupRestoreRequestDto restoreRequest = BackupRestoreRequestDto.builder()
                                .backupId(backupDto.getId())
                                .restoreMode("MERGE")
                                .selectedCategories(List.of("SETTINGS"))
                                .isTestRestore(false)
                                .build();

                // First restore
                BackupRestoreLog log1 = backupRestoreService.executeRestore(TENANT_SOURCE, USERNAME, restoreRequest);
                assertThat(log1.getStatus()).isEqualTo("COMPLETED");

                // Second restore of same backup
                BackupRestoreLog log2 = backupRestoreService.executeRestore(TENANT_SOURCE, USERNAME, restoreRequest);
                assertThat(log2.getStatus()).isEqualTo("COMPLETED");
        }

        @Test
        @DisplayName("Verify test-restore simulation mode performs validation without altering database records")
        void testTestRestoreSimulationMode() {
                CreateBackupRequestDto bkpRequest = CreateBackupRequestDto.builder()
                                .backupType("FULL")
                                .dataCategories(List.of("CATALOG"))
                                .build();

                BackupRecordDto backupDto = backupExecutionService.createBackup(TENANT_SOURCE, USERNAME, bkpRequest,
                                "FULL");

                BackupRestoreRequestDto restoreRequest = BackupRestoreRequestDto.builder()
                                .backupId(backupDto.getId())
                                .restoreMode("MERGE")
                                .selectedCategories(List.of("CATALOG"))
                                .isTestRestore(true)
                                .build();

                BackupRestoreLog log = backupRestoreService.executeRestore(TENANT_SOURCE, USERNAME, restoreRequest);
                assertThat(log.getStatus()).isEqualTo("COMPLETED");
                assertThat(log.getRecordsRestored()).isEqualTo(0);
                assertThat(log.getIsTestRestore()).isTrue();

                BackupRecord refreshed = backupRecordRepository.findById(backupDto.getId()).orElseThrow();
                assertThat(refreshed.getIsTestRestorePassed()).isTrue();
        }
}
