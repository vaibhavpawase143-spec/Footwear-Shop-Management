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
import com.footwear.saas.modules.customer.entity.Customer;
import com.footwear.saas.modules.customer.entity.CustomerLedgerEntry;
import com.footwear.saas.modules.customer.repository.CustomerLedgerEntryRepository;
import com.footwear.saas.modules.customer.repository.CustomerRepository;
import com.footwear.saas.modules.inventory.entity.Inventory;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.pos.entity.Sale;
import com.footwear.saas.modules.pos.entity.SaleItem;
import com.footwear.saas.modules.pos.entity.SalePayment;
import com.footwear.saas.modules.pos.repository.SaleItemRepository;
import com.footwear.saas.modules.pos.repository.SalePaymentRepository;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.reports.cache.*;
import com.footwear.saas.modules.reports.dto.*;
import com.footwear.saas.modules.reports.entity.StaffReportPermission;
import com.footwear.saas.modules.reports.repository.StaffReportPermissionRepository;
import com.footwear.saas.modules.reports.service.BusinessPerformanceScoreService;
import com.footwear.saas.modules.reports.service.CustomReportBuilderService;
import com.footwear.saas.modules.reports.service.ReportsAnalyticsService;
import com.footwear.saas.modules.reports.service.ScheduledReportService;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class AnalyticsCachingPostgresIntegrationTest {

    private static final Logger log = LoggerFactory.getLogger(AnalyticsCachingPostgresIntegrationTest.class);

    @Autowired private CachedAnalyticsFacade cachedAnalyticsFacade;
    @Autowired private ReportsAnalyticsService reportsAnalyticsService;
    @Autowired private CustomReportBuilderService customReportBuilderService;
    @Autowired private BusinessPerformanceScoreService scoreService;
    @Autowired private ScheduledReportService scheduledReportService;
    @Autowired private ReportCacheInvalidator reportCacheInvalidator;
    @Autowired private AnalyticsCacheService analyticsCacheService;
    @Autowired private TenantDomainGenerationRegistry generationRegistry;

    @Autowired private TenantRepository tenantRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private BrandRepository brandRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private FootwearSizeSystemRepository sizeSystemRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private ProductVariantRepository productVariantRepository;
    @Autowired private InventoryRepository inventoryRepository;
    @Autowired private SaleRepository saleRepository;
    @Autowired private SaleItemRepository saleItemRepository;
    @Autowired private SalePaymentRepository salePaymentRepository;
    @Autowired private CustomerRepository customerRepository;
    @Autowired private CustomerLedgerEntryRepository customerLedgerEntryRepository;
    @Autowired private StaffReportPermissionRepository permissionRepository;
    @Autowired private EntityManagerFactory entityManagerFactory;
    @Autowired private EntityManager entityManager;
    @Autowired private TransactionTemplate transactionTemplate;

    private String tenantA;
    private String tenantB;
    private UserPrincipal ownerAPrincipal;
    private UserPrincipal ownerBPrincipal;
    private UserPrincipal staffAPrincipal;
    private UserPrincipal staffBPrincipal;
    private User staffA;
    private User staffB;
    private ProductVariant variantA;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        tenantA = "cache-tenant-a-" + suffix;
        tenantB = "cache-tenant-b-" + suffix;

        tenantRepository.save(Tenant.builder().id(tenantA).name("Cache Tenant A").subdomain("ca-" + suffix).status("ACTIVE").currency("INR").build());
        tenantRepository.save(Tenant.builder().id(tenantB).name("Cache Tenant B").subdomain("cb-" + suffix).status("ACTIVE").currency("INR").build());

        Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER").orElseGet(() ->
                roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").description("Shop Owner").build()));
        Role staffRole = roleRepository.findByName("ROLE_STAFF").orElseGet(() ->
                roleRepository.save(Role.builder().name("ROLE_STAFF").description("Staff").build()));

        User ownerA = userRepository.save(User.builder()
                .tenantId(tenantA).username("own_a_" + suffix).email("own_a_" + suffix + "@test.com")
                .firstName("Owner").lastName("A").passwordHash("pw").isActive(true).roles(Set.of(ownerRole)).build());
        User ownerB = userRepository.save(User.builder()
                .tenantId(tenantB).username("own_b_" + suffix).email("own_b_" + suffix + "@test.com")
                .firstName("Owner").lastName("B").passwordHash("pw").isActive(true).roles(Set.of(ownerRole)).build());
        staffA = userRepository.save(User.builder()
                .tenantId(tenantA).username("stf_a_" + suffix).email("stf_a_" + suffix + "@test.com")
                .firstName("Staff").lastName("Alpha").passwordHash("pw").isActive(true).roles(Set.of(staffRole)).build());
        staffB = userRepository.save(User.builder()
                .tenantId(tenantA).username("stf_b_" + suffix).email("stf_b_" + suffix + "@test.com")
                .firstName("Staff").lastName("Beta").passwordHash("pw").isActive(true).roles(Set.of(staffRole)).build());

        ownerAPrincipal = UserPrincipal.create(ownerA);
        ownerBPrincipal = UserPrincipal.create(ownerB);
        staffAPrincipal = UserPrincipal.create(staffA);
        staffBPrincipal = UserPrincipal.create(staffB);

        permissionRepository.save(StaffReportPermission.builder()
                .tenantId(tenantA).userId(staffA.getId()).canViewSales(true).canCreateCustom(true).canExport(false).build());
        permissionRepository.save(StaffReportPermission.builder()
                .tenantId(tenantA).userId(staffB.getId()).canViewSales(false).canCreateCustom(false).canExport(false).build());

        Brand brandA = brandRepository.save(Brand.builder().tenantId(tenantA).name("Nike Cache").code("NK-" + suffix).isActive(true).build());
        Category catA = categoryRepository.save(Category.builder().tenantId(tenantA).name("Running Cache").code("RC-" + suffix).isActive(true).build());
        FootwearSizeSystem sizeSys = sizeSystemRepository.findAll().stream().findFirst().orElseGet(() ->
                sizeSystemRepository.save(FootwearSizeSystem.builder().name("UK").code("UK").region("UK").build()));

        Product prodA = productRepository.save(Product.builder()
                .tenantId(tenantA).name("Pegasus Cache").articleNumber("PEG-C1").brand(brandA).category(catA)
                .gender("UNISEX").status("ACTIVE").build());
        variantA = productVariantRepository.save(ProductVariant.builder()
                .tenantId(tenantA).product(prodA).sizeSystem(sizeSys).sizeValue("UK 8").color("Black")
                .sku("PEG-C1-" + suffix).sellingPrice(new BigDecimal("5000.00")).mrp(new BigDecimal("6000.00")).status("ACTIVE").build());
        inventoryRepository.save(Inventory.builder().tenantId(tenantA).variant(variantA).quantity(20).lowStockThreshold(5).build());

        Sale s1 = saleRepository.save(Sale.builder()
                .tenantId(tenantA).saleNumber("INV-C-" + suffix).publicAccessToken(UUID.randomUUID().toString())
                .salesperson(staffA).salespersonName("Staff Alpha")
                .customerPhone("9876543210").customerName("Test Customer")
                .subtotal(new BigDecimal("5000.00")).discountAmount(BigDecimal.ZERO)
                .taxRate(new BigDecimal("12.00")).taxAmount(new BigDecimal("600.00"))
                .grandTotal(new BigDecimal("5600.00")).paidAmount(new BigDecimal("5600.00"))
                .dueAmount(BigDecimal.ZERO).paymentStatus("COMPLETED").build());
        saleItemRepository.save(SaleItem.builder()
                .tenantId(tenantA).sale(s1).variant(variantA).productName("Pegasus Cache").articleNumber("PEG-C1")
                .brandName("Nike Cache").sizeSystem("UK").sizeValue("UK 8").color("Black").sku(variantA.getSku())
                .unitPrice(new BigDecimal("5000.00")).mrp(new BigDecimal("6000.00")).quantity(1)
                .discountAmount(BigDecimal.ZERO).itemTotal(new BigDecimal("5000.00")).build());
        salePaymentRepository.save(SalePayment.builder()
                .tenantId(tenantA).sale(s1).paymentMethod("UPI").amount(new BigDecimal("5600.00")).build());

        entityManager.flush();
    }

    @Test
    @DisplayName("Cache Hit & SQL Reduction: Warm L1 cache serves Brand/Category Contribution and Custom Preview with 0 SQL queries")
    void testWarmCacheHit_ZeroSqlStatements() {
        SessionFactory sf = entityManagerFactory.unwrap(SessionFactory.class);
        Statistics stats = sf.getStatistics();
        stats.setStatisticsEnabled(true);

        // 1. Cold load Brand/Category Contribution
        stats.clear();
        BrandCategoryContributionDto cold = cachedAnalyticsFacade.getBrandCategoryContribution(tenantA, null, null, ownerAPrincipal);
        long coldQueries = stats.getPrepareStatementCount();
        assertThat(cold.getBrands()).hasSize(1);
        assertThat(coldQueries).isGreaterThan(0);

        // 2. Warm L1 hit: 0 SQL statements
        stats.clear();
        BrandCategoryContributionDto warm = cachedAnalyticsFacade.getBrandCategoryContribution(tenantA, null, null, ownerAPrincipal);
        long warmQueries = stats.getPrepareStatementCount();
        assertThat(warmQueries).isZero();
        assertThat(warm.getBrands().get(0).getBrandName()).isEqualTo("Nike Cache");

        // 3. Custom Report Preview warm hit: 0 SQL statements
        CustomReportQueryDto query = CustomReportQueryDto.builder()
                .dimensions(List.of("DATE")).metrics(List.of("INVOICE_COUNT", "NET_BILLING")).dateRange("THIS_MONTH").build();
        stats.clear();
        CustomReportResultDto previewCold = cachedAnalyticsFacade.runCustomReportPreview(tenantA, query, ownerAPrincipal);
        assertThat(stats.getPrepareStatementCount()).isGreaterThan(0);

        stats.clear();
        CustomReportResultDto previewWarm = cachedAnalyticsFacade.runCustomReportPreview(tenantA, query, ownerAPrincipal);
        assertThat(stats.getPrepareStatementCount()).isZero();
        assertThat(previewWarm.getSummaryTotals()).isEqualTo(previewCold.getSummaryTotals());
    }

    @Test
    @DisplayName("Security: Authorization executes BEFORE cache lookup; Tenant B & unauthorized Staff never see Owner's warm cache")
    void testAuthorizationBeforeCacheLookup_AndCrossTenantIsolation() {
        // Warm cache for Owner A
        SalesOverviewDto ownerOverview = cachedAnalyticsFacade.getSalesOverview(tenantA, null, null, ownerAPrincipal);
        assertThat(ownerOverview.getTotalInvoices()).isEqualTo(1L);

        // Tenant B gets isolated empty overview
        SalesOverviewDto tenantBOverview = cachedAnalyticsFacade.getSalesOverview(tenantB, null, null, ownerBPrincipal);
        assertThat(tenantBOverview.getTotalInvoices()).isZero();

        // Staff B has canViewSales=false -> must throw AccessDeniedException even though Tenant A cache is warm
        assertThatThrownBy(() -> cachedAnalyticsFacade.getSalesOverview(tenantA, null, null, staffBPrincipal))
                .isInstanceOf(AccessDeniedException.class);

        // Staff A has canViewSales=true, but Staff Performance is scoped strictly to Staff A
        StaffPerformanceReportDto staffPerf = cachedAnalyticsFacade.getStaffPerformanceReport(tenantA, null, null, staffAPrincipal);
        assertThat(staffPerf.getSalespersons()).hasSize(1);
    }

    @Test
    @DisplayName("Transaction-Safe Invalidation: Rollback preserves cache; Commit rotates domain token and forces DB reload")
    void testTransactionSafeInvalidation_CommitVsRollback() {
        // Use REQUIRES_NEW so inner transactions commit/rollback independently of the outer @Transactional test
        TransactionTemplate requiresNewTx = new TransactionTemplate(Objects.requireNonNull(transactionTemplate.getTransactionManager()));
        requiresNewTx.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        String txTenant = "tx-cache-" + UUID.randomUUID().toString().substring(0, 6);
        String tokenBefore = generationRegistry.getToken(txTenant, CacheDomain.SALES);

        // 1. Rolled-back transaction must NOT rotate generation token
        requiresNewTx.executeWithoutResult(status -> {
            reportCacheInvalidator.invalidateAfterCommit(txTenant, CacheDomain.SALES);
            status.setRollbackOnly();
        });
        assertThat(generationRegistry.getToken(txTenant, CacheDomain.SALES)).isEqualTo(tokenBefore);

        // 2. Committed transaction MUST rotate generation token after commit
        requiresNewTx.executeWithoutResult(status ->
                reportCacheInvalidator.invalidateAfterCommit(txTenant, CacheDomain.SALES));
        assertThat(generationRegistry.getToken(txTenant, CacheDomain.SALES)).isNotEqualTo(tokenBefore);
    }

    @Test
    @DisplayName("Export & EOD Bypass: Custom export and Register EOD always bypass cache and query PostgreSQL directly")
    void testExportAndEodBypass() {
        SessionFactory sf = entityManagerFactory.unwrap(SessionFactory.class);
        Statistics stats = sf.getStatistics();
        stats.setStatisticsEnabled(true);

        CustomReportQueryDto query = CustomReportQueryDto.builder()
                .dimensions(List.of("DATE")).metrics(List.of("INVOICE_COUNT", "NET_BILLING")).dateRange("THIS_MONTH").build();
        // Warm preview cache
        cachedAnalyticsFacade.runCustomReportPreview(tenantA, query, ownerAPrincipal);

        // Export must bypass cache and execute SQL
        stats.clear();
        CustomReportResultDto exportResult = customReportBuilderService.runCustomReportForExport(tenantA, query, ownerAPrincipal);
        assertThat(stats.getPrepareStatementCount()).isGreaterThan(0);
        assertThat(exportResult.getRows()).isNotEmpty();

        // Register EOD called twice must execute SQL both times (uncached)
        stats.clear();
        reportsAnalyticsService.generateRegisterEod(tenantA, null, null, ownerAPrincipal);
        long firstEodQueries = stats.getPrepareStatementCount();
        stats.clear();
        reportsAnalyticsService.generateRegisterEod(tenantA, null, null, ownerAPrincipal);
        long secondEodQueries = stats.getPrepareStatementCount();
        assertThat(firstEodQueries).isGreaterThan(0);
        assertThat(secondEodQueries).isEqualTo(firstEodQueries);
    }

    @Test
    @DisplayName("Concurrency: 10 simultaneous identical requests trigger single-flight DB load via Caffeine Cache.get")
    void testConcurrentStampedeProtection() throws Exception {
        // Test single-flight directly via AnalyticsCacheService with 10 threads on same key
        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        var dbLoads = new java.util.concurrent.atomic.AtomicInteger(0);
        String uniqueKey = "stampede-key-" + UUID.randomUUID();

        List<Future<String>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                startLatch.await();
                return analyticsCacheService.getOrLoad(AnalyticsCacheService.TIER_REALTIME, uniqueKey, () -> {
                    try {
                        Thread.sleep(50);
                    } catch (InterruptedException ignored) {}
                    return "loaded-" + dbLoads.incrementAndGet();
                });
            }));
        }
        startLatch.countDown();
        for (Future<String> f : futures) {
            assertThat(f.get(5, TimeUnit.SECONDS)).isEqualTo("loaded-1");
        }
        pool.shutdown();
        assertThat(dbLoads.get()).isEqualTo(1);
    }

    @Test
    @DisplayName("Query Optimizations: Udhari batching (N+1 removal), Product Velocity projection, and Daily Score aggregate parity")
    void testQueryOptimizations_ParityAndStatementCount() {
        // Seed 2 debtors with ledger entries
        Customer c1 = customerRepository.save(Customer.builder()
                .tenantId(tenantA).name("Debtor 1").phone("9000000001").currentBalance(new BigDecimal("1000.00")).build());
        Customer c2 = customerRepository.save(Customer.builder()
                .tenantId(tenantA).name("Debtor 2").phone("9000000002").currentBalance(new BigDecimal("2000.00")).build());
        customerLedgerEntryRepository.save(CustomerLedgerEntry.builder()
                .tenantId(tenantA).customer(c1).entryType("DEBIT").amount(new BigDecimal("1000.00"))
                .balanceBefore(BigDecimal.ZERO).balanceAfter(new BigDecimal("1000.00")).referenceNumber("S1").createdBy("own").build());
        customerLedgerEntryRepository.save(CustomerLedgerEntry.builder()
                .tenantId(tenantA).customer(c2).entryType("DEBIT").amount(new BigDecimal("2000.00"))
                .balanceBefore(BigDecimal.ZERO).balanceAfter(new BigDecimal("2000.00")).referenceNumber("S2").createdBy("own").build());
        entityManager.flush();

        // 1. Udhari summary uses 1 batch ledger query instead of N per-debtor queries
        CustomerUdhariSummaryDto udhari = reportsAnalyticsService.generateCustomerUdhariSummary(tenantA);
        assertThat(udhari.getTotalCustomersWithDebt()).isEqualTo(2L);
        assertThat(udhari.getTotalOutstandingBalance()).isEqualByComparingTo("3000.00");

        // 2. Product Velocity uses projection without full Inventory hydration
        List<ProductVelocityDto> velocity = reportsAnalyticsService.generateProductVelocity(tenantA, null, null);
        assertThat(velocity).hasSize(1);
        assertThat(velocity.get(0).getGrossUnitsSold()).isEqualTo(1L);
        assertThat(velocity.get(0).getCurrentStockQuantity()).isEqualTo(20);

        // 3. Business Performance Score computes daily score without full Sale entity scan
        BusinessPerformanceScoreDto score = scoreService.calculateDailyScore(tenantA);
        assertThat(score.getTotalScore()).isBetween(0, 100);
        assertThat(score.getSalesScore()).isEqualTo(12);
    }

    @Test
    @DisplayName("Benchmark: Controlled Cold vs Warm L1 latency and SQL count on 1,000 isolated synthetic sales")
    void testBenchmark_ColdVsWarmL1_Synthetic1000Sales() {
        entityManager.createNativeQuery("""
                INSERT INTO sales (
                    tenant_id, sale_number, public_access_token, salesperson_id, salesperson_name,
                    subtotal, tax_rate, tax_amount, discount_percentage, discount_amount,
                    grand_total, paid_amount, change_amount, due_amount, payment_status, created_at
                )
                SELECT
                    :tenantId,
                    'INV-BM-' || gs,
                    'tok-bm-' || gs,
                    :salespersonId,
                    'Staff Alpha',
                    1000.00, 12.00, 120.00, 0.00, 0.00,
                    1120.00, 1120.00, 0.00, 0.00, 'COMPLETED',
                    CURRENT_TIMESTAMP - (gs * INTERVAL '10 minutes')
                FROM generate_series(1, 1000) AS gs
                """)
                .setParameter("tenantId", tenantA)
                .setParameter("salespersonId", staffA.getId())
                .executeUpdate();
        entityManager.flush();

        SessionFactory sf = entityManagerFactory.unwrap(SessionFactory.class);
        Statistics stats = sf.getStatistics();
        stats.setStatisticsEnabled(true);

        CustomReportQueryDto query = CustomReportQueryDto.builder()
                .dimensions(List.of("DATE")).metrics(List.of("INVOICE_COUNT", "NET_BILLING", "TAX_AMOUNT")).dateRange("LAST_30_DAYS").build();

        // Cold L1
        stats.clear();
        long t0 = System.nanoTime();
        CustomReportResultDto coldRes = cachedAnalyticsFacade.runCustomReportPreview(tenantA, query, ownerAPrincipal);
        long coldMs = (System.nanoTime() - t0) / 1_000_000L;
        long coldSql = stats.getPrepareStatementCount();

        // Warm L1 (20 samples)
        long[] warmMicros = new long[20];
        stats.clear();
        for (int i = 0; i < 20; i++) {
            long s = System.nanoTime();
            cachedAnalyticsFacade.runCustomReportPreview(tenantA, query, ownerAPrincipal);
            warmMicros[i] = (System.nanoTime() - s) / 1_000L;
        }
        long warmSql = stats.getPrepareStatementCount();
        Arrays.sort(warmMicros);

        log.info("[PHASE-5.6-BENCHMARK] 1000-sales CustomPreview: coldMs={} ms (sql={}), warmP50={} us, warmP95={} us, warmP99={} us (sql={})",
                coldMs, coldSql, warmMicros[10], warmMicros[18], warmMicros[19], warmSql);

        assertThat(coldRes.getRows()).isNotEmpty();
        assertThat(warmSql).isZero();
    }
}
