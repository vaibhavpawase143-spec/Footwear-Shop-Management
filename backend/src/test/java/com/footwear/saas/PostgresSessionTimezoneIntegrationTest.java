package com.footwear.saas;

import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.reports.repository.projection.HourlyRushProjection;
import com.footwear.saas.modules.reports.repository.projection.SalesOverviewProjection;
import com.footwear.saas.modules.reports.repository.projection.SalesTrendProjection;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
public class PostgresSessionTimezoneIntegrationTest {

    private static final String TENANT_ID = "tenant-tz-boundary-test";
    private static final int BASELINE_SALES_COUNT = 12;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private SaleRepository saleRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private Long testUserId;
    private Instant windowStart;
    private Instant windowEnd;
    private int salesCountBeforeTest;

    @BeforeEach
    void setUp() {
        cleanUp();

        // 0. Verify test data isolation baseline before setup
        salesCountBeforeTest = jdbcTemplate.queryForObject("SELECT count(*) FROM sales", Integer.class);

        // Verify tenant has 0 records before setup
        int tenantSalesBefore = jdbcTemplate.queryForObject("SELECT count(*) FROM sales WHERE tenant_id = ?", Integer.class, TENANT_ID);
        assertThat(tenantSalesBefore).isEqualTo(0);

        // 1. Create isolated test tenant
        jdbcTemplate.update("""
            INSERT INTO tenants (id, name, subdomain, currency, timezone, status, created_at, updated_at)
            VALUES (?, 'Timezone Test Shop', 'tz-shop', 'INR', 'Asia/Kolkata', 'ACTIVE', NOW(), NOW())
        """, TENANT_ID);

        // 2. Create test salesperson user
        testUserId = jdbcTemplate.queryForObject("""
            INSERT INTO users (tenant_id, username, email, password_hash, first_name, last_name, is_active, created_at, updated_at)
            VALUES (?, 'tz_sales_user', 'tz_user@example.com', '$2a$10$abcdefghijklmnopqrstuvwxyz1234567890', 'TZ', 'User', true, NOW(), NOW())
            RETURNING id
        """, Long.class, TENANT_ID);

        // 3. Define strict absolute reporting window: 2026-11-20T10:00:00Z to 2026-11-20T18:00:00Z
        windowStart = Instant.parse("2026-11-20T10:00:00Z");
        windowEnd   = Instant.parse("2026-11-20T18:00:00Z");

        // 4. Insert 4 records to test boundary conditions:
        // Record 1: start - 1 second (MUST BE EXCLUDED)
        insertSale("INV-TZ-001", windowStart.minusSeconds(1), new BigDecimal("100.00"));

        // Record 2: exactly at start (MUST BE INCLUDED: half-open [start, end))
        insertSale("INV-TZ-002", windowStart, new BigDecimal("250.00"));

        // Record 3: end - 1 second (MUST BE INCLUDED: half-open [start, end))
        insertSale("INV-TZ-003", windowEnd.minusSeconds(1), new BigDecimal("350.00"));

        // Record 4: exactly at end (MUST BE EXCLUDED: half-open [start, end))
        insertSale("INV-TZ-004", windowEnd, new BigDecimal("500.00"));

        Integer salesWithTestRecords = jdbcTemplate.queryForObject("SELECT count(*) FROM sales", Integer.class);
        assertThat(salesWithTestRecords)
                .as("Total sales during test execution equals baseline + 4 test records")
                .isEqualTo(salesCountBeforeTest + 4);
    }

    @AfterEach
    void tearDown() {
        cleanUp();
        Integer salesAfter = jdbcTemplate.queryForObject("SELECT count(*) FROM sales", Integer.class);
        assertThat(salesAfter)
                .as("Sales count after test cleanup must return exactly to the pre-test count")
                .isEqualTo(salesCountBeforeTest);

        int tenantSalesAfter = jdbcTemplate.queryForObject("SELECT count(*) FROM sales WHERE tenant_id = ?", Integer.class, TENANT_ID);
        assertThat(tenantSalesAfter)
                .as("Isolated test tenant records must be completely deleted")
                .isEqualTo(0);
    }

    private void cleanUp() {
        jdbcTemplate.update("DELETE FROM sale_payments WHERE tenant_id = ?", TENANT_ID);
        jdbcTemplate.update("DELETE FROM sale_items WHERE tenant_id = ?", TENANT_ID);
        jdbcTemplate.update("DELETE FROM sales WHERE tenant_id = ?", TENANT_ID);
        jdbcTemplate.update("DELETE FROM users WHERE tenant_id = ?", TENANT_ID);
        jdbcTemplate.update("DELETE FROM tenants WHERE id = ?", TENANT_ID);
    }

    private void insertSale(String saleNumber, Instant createdAt, BigDecimal amount) {
        jdbcTemplate.update("""
            INSERT INTO sales (
                tenant_id, sale_number, public_access_token, salesperson_id, salesperson_name,
                subtotal, tax_amount, discount_amount, grand_total, paid_amount, change_amount,
                due_amount, payment_status, created_at
            ) VALUES (?, ?, ?, ?, 'TZ User', ?, 0.00, 0.00, ?, ?, 0.00, 0.00, 'PAID', ?)
        """,
                TENANT_ID,
                saleNumber,
                UUID.randomUUID().toString().replace("-", ""),
                testUserId,
                amount,
                amount,
                amount,
                Timestamp.from(createdAt)
        );
    }

    @Test
    @DisplayName("Phase 2.1.3 — Actual SaleRepository Queries: Identical absolute boundary results under UTC vs Asia/Kolkata with connection reset")
    void testPostgresSessionTimezone_BoundaryIndependence() {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);

        // Execute in single transaction to ensure connection reuse while explicitly altering session timezone
        tx.execute(status -> {
            try {
                // =================================================================
                // 1. Execute under session timezone UTC
                // =================================================================
                entityManager.createNativeQuery("SET TIME ZONE 'UTC'").executeUpdate();

                // 1a. Test aggregateSalesOverview (JPQL)
                SalesOverviewProjection utcOverview = saleRepository.aggregateSalesOverview(
                        TENANT_ID, windowStart, windowEnd);

                assertThat(utcOverview).isNotNull();
                assertThat(utcOverview.getTotalInvoices()).isEqualTo(2L);
                assertThat(utcOverview.getGrossBillingAmount()).isEqualByComparingTo("600.00"); // 250 + 350

                // 1b. Test calculateSalesTotalForPeriod (JPQL)
                BigDecimal utcTotal = saleRepository.calculateSalesTotalForPeriod(TENANT_ID, windowStart, windowEnd);
                assertThat(utcTotal).isEqualByComparingTo("600.00");

                // 1c. Test countSalesForPeriod (JPQL)
                long utcCount = saleRepository.countSalesForPeriod(TENANT_ID, windowStart, windowEnd);
                assertThat(utcCount).isEqualTo(2L);

                // 1d. Test aggregateHourlyRush (Native Query)
                List<HourlyRushProjection> utcHourly = saleRepository.aggregateHourlyRush(TENANT_ID, windowStart, windowEnd);
                long utcHourlyInvoices = utcHourly.stream().mapToLong(HourlyRushProjection::getInvoiceCount).sum();
                assertThat(utcHourlyInvoices).isEqualTo(2L);

                // 1e. Test aggregateDailyTrend (Native Query)
                List<SalesTrendProjection> utcTrend = saleRepository.aggregateDailyTrend(TENANT_ID, windowStart, windowEnd);
                long utcTrendInvoices = utcTrend.stream().mapToLong(SalesTrendProjection::getInvoiceCount).sum();
                assertThat(utcTrendInvoices).isEqualTo(2L);

                // =================================================================
                // 2. Execute under session timezone Asia/Kolkata (+05:30)
                // =================================================================
                entityManager.createNativeQuery("SET TIME ZONE 'Asia/Kolkata'").executeUpdate();

                // 2a. Test aggregateSalesOverview (JPQL)
                SalesOverviewProjection istOverview = saleRepository.aggregateSalesOverview(
                        TENANT_ID, windowStart, windowEnd);

                assertThat(istOverview).isNotNull();
                assertThat(istOverview.getTotalInvoices()).isEqualTo(2L);
                assertThat(istOverview.getGrossBillingAmount()).isEqualByComparingTo("600.00");

                // 2b. Test calculateSalesTotalForPeriod (JPQL)
                BigDecimal istTotal = saleRepository.calculateSalesTotalForPeriod(TENANT_ID, windowStart, windowEnd);
                assertThat(istTotal).isEqualByComparingTo("600.00");

                // 2c. Test countSalesForPeriod (JPQL)
                long istCount = saleRepository.countSalesForPeriod(TENANT_ID, windowStart, windowEnd);
                assertThat(istCount).isEqualTo(2L);

                // 2d. Test aggregateHourlyRush (Native Query)
                List<HourlyRushProjection> istHourly = saleRepository.aggregateHourlyRush(TENANT_ID, windowStart, windowEnd);
                long istHourlyInvoices = istHourly.stream().mapToLong(HourlyRushProjection::getInvoiceCount).sum();
                assertThat(istHourlyInvoices).isEqualTo(2L);

                // 2e. Test aggregateDailyTrend (Native Query)
                List<SalesTrendProjection> istTrend = saleRepository.aggregateDailyTrend(TENANT_ID, windowStart, windowEnd);
                long istTrendInvoices = istTrend.stream().mapToLong(SalesTrendProjection::getInvoiceCount).sum();
                assertThat(istTrendInvoices).isEqualTo(2L);

                // =================================================================
                // 3. Strict mathematical equivalence assertions
                // =================================================================
                assertThat(utcOverview.getTotalInvoices())
                        .as("UTC and Asia/Kolkata sales count must be strictly identical")
                        .isEqualTo(istOverview.getTotalInvoices());

                assertThat(utcOverview.getGrossBillingAmount())
                        .as("UTC and Asia/Kolkata gross billing sum must be strictly identical")
                        .isEqualByComparingTo(istOverview.getGrossBillingAmount());

                assertThat(utcTotal).isEqualByComparingTo(istTotal);
                assertThat(utcCount).isEqualTo(istCount);
                assertThat(utcHourlyInvoices).isEqualTo(istHourlyInvoices);
                assertThat(utcTrendInvoices).isEqualTo(istTrendInvoices);

            } finally {
                // Safely reset connection session timezone back to default
                entityManager.createNativeQuery("RESET TIME ZONE").executeUpdate();
            }

            return null;
        });
    }

    @Test
    @DisplayName("Phase 2.1.3 — Null Start/End Parameter Handling: Verify no SQLState 42P18 on actual queries")
    void testNullParameterHandling_NoSqlState42P18() {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);

        tx.execute(status -> {
            try {
                // All 4 test records should be returned when start and end parameters are null
                SalesOverviewProjection overview = saleRepository.aggregateSalesOverview(TENANT_ID, null, null);
                assertThat(overview).isNotNull();
                assertThat(overview.getTotalInvoices()).isEqualTo(4L);
                assertThat(overview.getGrossBillingAmount()).isEqualByComparingTo("1200.00"); // 100 + 250 + 350 + 500

                BigDecimal total = saleRepository.calculateSalesTotalForPeriod(TENANT_ID, null, null);
                assertThat(total).isEqualByComparingTo("1200.00");

                long count = saleRepository.countSalesForPeriod(TENANT_ID, null, null);
                assertThat(count).isEqualTo(4L);

                List<HourlyRushProjection> hourly = saleRepository.aggregateHourlyRush(TENANT_ID, null, null);
                long hourlyCount = hourly.stream().mapToLong(HourlyRushProjection::getInvoiceCount).sum();
                assertThat(hourlyCount).isEqualTo(4L);

                List<SalesTrendProjection> trend = saleRepository.aggregateDailyTrend(TENANT_ID, null, null);
                long trendCount = trend.stream().mapToLong(SalesTrendProjection::getInvoiceCount).sum();
                assertThat(trendCount).isEqualTo(4L);

            } finally {
                entityManager.createNativeQuery("RESET TIME ZONE").executeUpdate();
            }
            return null;
        });
    }

    @Test
    @DisplayName("Phase 2.1.3 — Direct JDBC Connection: SET TIME ZONE on raw connection confirms half-open interval and safe reset")
    void testDirectConnection_SetTimeZone_HalfOpenInterval() throws Exception {
        String sql = """
            SELECT
                COUNT(s.id) AS total_count,
                COALESCE(SUM(s.grand_total), 0) AS net_sales
            FROM sales s
            WHERE s.tenant_id = ?
              AND UPPER(COALESCE(s.payment_status, '')) != 'CANCELLED'
              AND (cast(? as timestamptz) IS NULL OR s.created_at >= ?)
              AND (cast(? as timestamptz) IS NULL OR s.created_at < ?)
        """;

        try (Connection conn = dataSource.getConnection()) {
            try {
                // Test Session 1: UTC
                conn.createStatement().execute("SET TIME ZONE 'UTC'");
                long utcCount;
                BigDecimal utcSum;
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setString(1, TENANT_ID);
                    ps.setTimestamp(2, Timestamp.from(windowStart));
                    ps.setTimestamp(3, Timestamp.from(windowStart));
                    ps.setTimestamp(4, Timestamp.from(windowEnd));
                    ps.setTimestamp(5, Timestamp.from(windowEnd));
                    try (ResultSet rs = ps.executeQuery()) {
                        assertThat(rs.next()).isTrue();
                        utcCount = rs.getLong("total_count");
                        utcSum = rs.getBigDecimal("net_sales");
                    }
                }

                // Test Session 2: Asia/Kolkata (+05:30)
                conn.createStatement().execute("SET TIME ZONE 'Asia/Kolkata'");
                long istCount;
                BigDecimal istSum;
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setString(1, TENANT_ID);
                    ps.setTimestamp(2, Timestamp.from(windowStart));
                    ps.setTimestamp(3, Timestamp.from(windowStart));
                    ps.setTimestamp(4, Timestamp.from(windowEnd));
                    ps.setTimestamp(5, Timestamp.from(windowEnd));
                    try (ResultSet rs = ps.executeQuery()) {
                        assertThat(rs.next()).isTrue();
                        istCount = rs.getLong("total_count");
                        istSum = rs.getBigDecimal("net_sales");
                    }
                }

                // Assertions
                assertThat(utcCount).isEqualTo(2L);
                assertThat(utcSum).isEqualByComparingTo("600.00");
                assertThat(istCount).isEqualTo(2L);
                assertThat(istSum).isEqualByComparingTo("600.00");

                assertThat(utcCount).isEqualTo(istCount);
                assertThat(utcSum).isEqualByComparingTo(istSum);

            } finally {
                conn.createStatement().execute("RESET TIME ZONE");
            }
        }
    }
}
