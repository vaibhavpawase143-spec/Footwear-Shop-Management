package com.footwear.saas;

import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.pos.entity.Sale;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.reports.repository.projection.ReturnSummaryProjection;
import com.footwear.saas.modules.returns.entity.ProductReturn;
import com.footwear.saas.modules.returns.repository.ProductReturnRepository;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class ProductReturnRepositoryPostgresIntegrationTest {

    @Autowired
    private ProductReturnRepository productReturnRepository;

    @Autowired
    private SaleRepository saleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private EntityManager entityManager;

    private Tenant tenant1;
    private Tenant tenant2;
    private User cashierA;
    private User cashierB;
    private User cashierC;
    private User cashierZero;
    private Sale sale1;
    private Sale sale2;

    @BeforeEach
    void setUp() {
        Role staffRole = roleRepository.findByName("ROLE_STAFF").orElseGet(() ->
                roleRepository.save(Role.builder().name("ROLE_STAFF").description("Staff Role").build()));

        // Setup Tenant 1
        tenant1 = tenantRepository.findById("pg-repo-tenant-1").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("pg-repo-tenant-1")
                        .name("PG Repo Test Tenant 1")
                        .subdomain("pg-repo-1")
                        .status("ACTIVE")
                        .currency("INR")
                        .build()));

        // Setup Tenant 2
        tenant2 = tenantRepository.findById("pg-repo-tenant-2").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("pg-repo-tenant-2")
                        .name("PG Repo Test Tenant 2")
                        .subdomain("pg-repo-2")
                        .status("ACTIVE")
                        .currency("INR")
                        .build()));

        // Setup Cashiers for Tenant 1
        cashierA = userRepository.save(User.builder()
                .tenantId("pg-repo-tenant-1")
                .username("cashier_a_" + UUID.randomUUID().toString().substring(0, 8))
                .email("cashier_a_" + UUID.randomUUID().toString().substring(0, 8) + "@test.com")
                .firstName("Cashier")
                .lastName("Alpha")
                .passwordHash("hash")
                .roles(Set.of(staffRole))
                .isActive(true)
                .build());

        cashierB = userRepository.save(User.builder()
                .tenantId("pg-repo-tenant-1")
                .username("cashier_b_" + UUID.randomUUID().toString().substring(0, 8))
                .email("cashier_b_" + UUID.randomUUID().toString().substring(0, 8) + "@test.com")
                .firstName("Cashier")
                .lastName("Beta")
                .passwordHash("hash")
                .roles(Set.of(staffRole))
                .isActive(true)
                .build());

        cashierZero = userRepository.save(User.builder()
                .tenantId("pg-repo-tenant-1")
                .username("cashier_zero_" + UUID.randomUUID().toString().substring(0, 8))
                .email("cashier_zero_" + UUID.randomUUID().toString().substring(0, 8) + "@test.com")
                .firstName("Cashier")
                .lastName("Zero")
                .passwordHash("hash")
                .roles(Set.of(staffRole))
                .isActive(true)
                .build());

        // Setup Cashier for Tenant 2
        cashierC = userRepository.save(User.builder()
                .tenantId("pg-repo-tenant-2")
                .username("cashier_c_" + UUID.randomUUID().toString().substring(0, 8))
                .email("cashier_c_" + UUID.randomUUID().toString().substring(0, 8) + "@test.com")
                .firstName("Cashier")
                .lastName("Gamma")
                .passwordHash("hash")
                .roles(Set.of(staffRole))
                .isActive(true)
                .build());

        // Setup Sales
        sale1 = saleRepository.save(Sale.builder()
                .tenantId("pg-repo-tenant-1")
                .saleNumber("SALE-PG-1-" + UUID.randomUUID().toString().substring(0, 6))
                .publicAccessToken(UUID.randomUUID().toString())
                .salesperson(cashierA)
                .salespersonName("Cashier Alpha")
                .subtotal(new BigDecimal("5000.00"))
                .taxRate(BigDecimal.ZERO)
                .taxAmount(BigDecimal.ZERO)
                .discountPercentage(BigDecimal.ZERO)
                .discountAmount(BigDecimal.ZERO)
                .grandTotal(new BigDecimal("5000.00"))
                .paidAmount(new BigDecimal("5000.00"))
                .paymentStatus("COMPLETED")
                .build());

        sale2 = saleRepository.save(Sale.builder()
                .tenantId("pg-repo-tenant-2")
                .saleNumber("SALE-PG-2-" + UUID.randomUUID().toString().substring(0, 6))
                .publicAccessToken(UUID.randomUUID().toString())
                .salesperson(cashierC)
                .salespersonName("Cashier Gamma")
                .subtotal(new BigDecimal("3000.00"))
                .taxRate(BigDecimal.ZERO)
                .taxAmount(BigDecimal.ZERO)
                .discountPercentage(BigDecimal.ZERO)
                .discountAmount(BigDecimal.ZERO)
                .grandTotal(new BigDecimal("3000.00"))
                .paidAmount(new BigDecimal("3000.00"))
                .paymentStatus("COMPLETED")
                .build());

        entityManager.flush();
    }

    private ProductReturn createReturn(String tenantId, User cashier, Sale sale, String type,
                                      BigDecimal totalReturn, BigDecimal netRefund, String refundMethod,
                                      BigDecimal additionalPayment, String addMethod) {
        ProductReturn pr = ProductReturn.builder()
                .tenantId(tenantId)
                .returnNumber("RET-" + UUID.randomUUID().toString().substring(0, 8))
                .returnType(type)
                .sale(sale)
                .originalSaleNumber(sale.getSaleNumber())
                .processedBy(cashier)
                .processedByName(cashier.getFirstName() + " " + cashier.getLastName())
                .totalReturnAmount(totalReturn)
                .replacementTotalAmount(BigDecimal.ZERO)
                .netRefundAmount(netRefund)
                .refundPaymentMethod(refundMethod)
                .additionalPaymentAmount(additionalPayment)
                .additionalPaymentMethod(addMethod)
                .reason("Test Audit Reason")
                .build();
        return productReturnRepository.save(pr);
    }

    @Test
    @DisplayName("Verify cashier-level filtering between two cashiers within the same tenant")
    void testCashierLevelFiltering_SameTenant() {
        Instant start = Instant.now().minus(Duration.ofHours(2));
        Instant end = Instant.now().plus(Duration.ofHours(2));

        // Cashier A returns:
        // 1. CASH refund 300, totalReturn 500, addPayment 0
        createReturn("pg-repo-tenant-1", cashierA, sale1, "RETURN",
                new BigDecimal("500.00"), new BigDecimal("300.00"), "CASH",
                BigDecimal.ZERO, null);
        // 2. UPI refund 200, totalReturn 400, addPayment 50 (UPI)
        createReturn("pg-repo-tenant-1", cashierA, sale1, "EXCHANGE",
                new BigDecimal("400.00"), new BigDecimal("200.00"), "UPI",
                new BigDecimal("50.00"), "UPI");

        // Cashier B returns:
        // 3. CASH refund 700, totalReturn 1000, addPayment 150 (CASH)
        createReturn("pg-repo-tenant-1", cashierB, sale1, "EXCHANGE",
                new BigDecimal("1000.00"), new BigDecimal("700.00"), "CASH",
                new BigDecimal("150.00"), "CASH");

        entityManager.flush();
        entityManager.clear();

        // 1. Verify Cashier A aggregations
        ReturnSummaryProjection summaryA = productReturnRepository.aggregateReturnSummaryByProcessedBy(
                "pg-repo-tenant-1", cashierA.getId(), start, end);
        assertThat(summaryA).isNotNull();
        assertThat(summaryA.getReturnCount()).isEqualTo(2L); // 2 returns
        assertThat(summaryA.getTotalReturnAmount()).isEqualByComparingTo("900.00"); // 500 + 400
        assertThat(summaryA.getNetRefundAmount()).isEqualByComparingTo("500.00"); // 300 + 200
        assertThat(summaryA.getAdditionalPaymentAmount()).isEqualByComparingTo("50.00");  // 50

        BigDecimal cashRefundA = productReturnRepository.sumRefundsByMethodAndProcessedBy(
                "pg-repo-tenant-1", "CASH", cashierA.getId(), start, end);
        assertThat(cashRefundA).isEqualByComparingTo("300.00");

        BigDecimal upiRefundA = productReturnRepository.sumRefundsByMethodAndProcessedBy(
                "pg-repo-tenant-1", "UPI", cashierA.getId(), start, end);
        assertThat(upiRefundA).isEqualByComparingTo("200.00");

        BigDecimal cashAddA = productReturnRepository.sumExchangeAdditionsByMethodAndProcessedBy(
                "pg-repo-tenant-1", "CASH", cashierA.getId(), start, end);
        assertThat(cashAddA).isEqualByComparingTo("0.00");

        BigDecimal upiAddA = productReturnRepository.sumExchangeAdditionsByMethodAndProcessedBy(
                "pg-repo-tenant-1", "UPI", cashierA.getId(), start, end);
        assertThat(upiAddA).isEqualByComparingTo("50.00");

        // 2. Verify Cashier B aggregations
        ReturnSummaryProjection summaryB = productReturnRepository.aggregateReturnSummaryByProcessedBy(
                "pg-repo-tenant-1", cashierB.getId(), start, end);
        assertThat(summaryB).isNotNull();
        assertThat(summaryB.getReturnCount()).isEqualTo(1L); // 1 return
        assertThat(summaryB.getTotalReturnAmount()).isEqualByComparingTo("1000.00");
        assertThat(summaryB.getNetRefundAmount()).isEqualByComparingTo("700.00");
        assertThat(summaryB.getAdditionalPaymentAmount()).isEqualByComparingTo("150.00");

        BigDecimal cashRefundB = productReturnRepository.sumRefundsByMethodAndProcessedBy(
                "pg-repo-tenant-1", "CASH", cashierB.getId(), start, end);
        assertThat(cashRefundB).isEqualByComparingTo("700.00");

        BigDecimal upiRefundB = productReturnRepository.sumRefundsByMethodAndProcessedBy(
                "pg-repo-tenant-1", "UPI", cashierB.getId(), start, end);
        assertThat(upiRefundB).isEqualByComparingTo("0.00");

        BigDecimal cashAddB = productReturnRepository.sumExchangeAdditionsByMethodAndProcessedBy(
                "pg-repo-tenant-1", "CASH", cashierB.getId(), start, end);
        assertThat(cashAddB).isEqualByComparingTo("150.00");

        BigDecimal upiAddB = productReturnRepository.sumExchangeAdditionsByMethodAndProcessedBy(
                "pg-repo-tenant-1", "UPI", cashierB.getId(), start, end);
        assertThat(upiAddB).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("Verify strict multi-tenant isolation across tenants")
    void testTenantIsolation() {
        Instant start = Instant.now().minus(Duration.ofHours(2));
        Instant end = Instant.now().plus(Duration.ofHours(2));

        // Create return in Tenant 1 for Cashier A
        createReturn("pg-repo-tenant-1", cashierA, sale1, "RETURN",
                new BigDecimal("500.00"), new BigDecimal("250.00"), "CASH",
                BigDecimal.ZERO, null);

        // Create return in Tenant 2 for Cashier C
        createReturn("pg-repo-tenant-2", cashierC, sale2, "RETURN",
                new BigDecimal("800.00"), new BigDecimal("400.00"), "CASH",
                BigDecimal.ZERO, null);

        entityManager.flush();
        entityManager.clear();

        // Cashier A querying Tenant 2: must yield zero
        ReturnSummaryProjection t2WithA = productReturnRepository.aggregateReturnSummaryByProcessedBy(
                "pg-repo-tenant-2", cashierA.getId(), start, end);
        assertThat(t2WithA).isNotNull();
        assertThat(t2WithA.getReturnCount()).isEqualTo(0L);
        assertThat(t2WithA.getTotalReturnAmount()).isEqualByComparingTo("0.00");

        BigDecimal refundT2WithA = productReturnRepository.sumRefundsByMethodAndProcessedBy(
                "pg-repo-tenant-2", "CASH", cashierA.getId(), start, end);
        assertThat(refundT2WithA).isEqualByComparingTo("0.00");

        // Cashier C querying Tenant 1: must yield zero
        ReturnSummaryProjection t1WithC = productReturnRepository.aggregateReturnSummaryByProcessedBy(
                "pg-repo-tenant-1", cashierC.getId(), start, end);
        assertThat(t1WithC).isNotNull();
        assertThat(t1WithC.getReturnCount()).isEqualTo(0L);

        BigDecimal refundT1WithC = productReturnRepository.sumRefundsByMethodAndProcessedBy(
                "pg-repo-tenant-1", "CASH", cashierC.getId(), start, end);
        assertThat(refundT1WithC).isEqualByComparingTo("0.00");

        // Cashier C in Tenant 2: must yield exactly Tenant 2's return
        ReturnSummaryProjection t2WithC = productReturnRepository.aggregateReturnSummaryByProcessedBy(
                "pg-repo-tenant-2", cashierC.getId(), start, end);
        assertThat(t2WithC).isNotNull();
        assertThat(t2WithC.getReturnCount()).isEqualTo(1L);
        assertThat(t2WithC.getTotalReturnAmount()).isEqualByComparingTo("800.00");
        assertThat(t2WithC.getNetRefundAmount()).isEqualByComparingTo("400.00");
    }

    @Test
    @DisplayName("Verify date range boundaries: [startDate, endDate) half-open interval")
    void testDateBoundaryHalfOpenInterval() {
        Instant boundaryStart = Instant.parse("2026-06-15T10:00:00Z");
        Instant boundaryEnd = Instant.parse("2026-06-15T12:00:00Z");

        // 1. Before startDate (09:59:59Z) -> EXCLUDED
        ProductReturn rBefore = createReturn("pg-repo-tenant-1", cashierA, sale1, "RETURN",
                new BigDecimal("100.00"), new BigDecimal("100.00"), "CASH", BigDecimal.ZERO, null);

        // 2. Exactly at startDate (10:00:00Z) -> INCLUDED (>= startDate)
        ProductReturn rAtStart = createReturn("pg-repo-tenant-1", cashierA, sale1, "RETURN",
                new BigDecimal("200.00"), new BigDecimal("200.00"), "CASH", BigDecimal.ZERO, null);

        // 3. Inside window (11:00:00Z) -> INCLUDED
        ProductReturn rInside = createReturn("pg-repo-tenant-1", cashierA, sale1, "RETURN",
                new BigDecimal("300.00"), new BigDecimal("300.00"), "CASH", BigDecimal.ZERO, null);

        // 4. Exactly at endDate (12:00:00Z) -> EXCLUDED (< endDate)
        ProductReturn rAtEnd = createReturn("pg-repo-tenant-1", cashierA, sale1, "RETURN",
                new BigDecimal("400.00"), new BigDecimal("400.00"), "CASH", BigDecimal.ZERO, null);

        // 5. After endDate (12:00:01Z) -> EXCLUDED
        ProductReturn rAfter = createReturn("pg-repo-tenant-1", cashierA, sale1, "RETURN",
                new BigDecimal("500.00"), new BigDecimal("500.00"), "CASH", BigDecimal.ZERO, null);

        entityManager.flush();

        // Update timestamps directly in PostgreSQL
        entityManager.createNativeQuery("UPDATE returns SET created_at = :ts WHERE id = :id")
                .setParameter("ts", boundaryStart.minusSeconds(1))
                .setParameter("id", rBefore.getId())
                .executeUpdate();

        entityManager.createNativeQuery("UPDATE returns SET created_at = :ts WHERE id = :id")
                .setParameter("ts", boundaryStart)
                .setParameter("id", rAtStart.getId())
                .executeUpdate();

        entityManager.createNativeQuery("UPDATE returns SET created_at = :ts WHERE id = :id")
                .setParameter("ts", boundaryStart.plusSeconds(3600))
                .setParameter("id", rInside.getId())
                .executeUpdate();

        entityManager.createNativeQuery("UPDATE returns SET created_at = :ts WHERE id = :id")
                .setParameter("ts", boundaryEnd)
                .setParameter("id", rAtEnd.getId())
                .executeUpdate();

        entityManager.createNativeQuery("UPDATE returns SET created_at = :ts WHERE id = :id")
                .setParameter("ts", boundaryEnd.plusSeconds(1))
                .setParameter("id", rAfter.getId())
                .executeUpdate();

        entityManager.flush();
        entityManager.clear();

        // Execute query
        ReturnSummaryProjection summary = productReturnRepository.aggregateReturnSummaryByProcessedBy(
                "pg-repo-tenant-1", cashierA.getId(), boundaryStart, boundaryEnd);

        assertThat(summary).isNotNull();
        // Only rAtStart and rInside should be counted (2 returns)
        assertThat(summary.getReturnCount()).isEqualTo(2L);
        // Total return amount: 200 + 300 = 500
        assertThat(summary.getTotalReturnAmount()).isEqualByComparingTo("500.00");
        // Net refund amount: 200 + 300 = 500
        assertThat(summary.getNetRefundAmount()).isEqualByComparingTo("500.00");

        BigDecimal cashRefund = productReturnRepository.sumRefundsByMethodAndProcessedBy(
                "pg-repo-tenant-1", "CASH", cashierA.getId(), boundaryStart, boundaryEnd);
        assertThat(cashRefund).isEqualByComparingTo("500.00");
    }

    @Test
    @DisplayName("Verify zero-result behavior when no returns exist for cashier")
    void testZeroResultBehavior() {
        Instant start = Instant.now().minus(Duration.ofHours(2));
        Instant end = Instant.now().plus(Duration.ofHours(2));

        // CashierZero has no returns
        ReturnSummaryProjection summary = productReturnRepository.aggregateReturnSummaryByProcessedBy(
                "pg-repo-tenant-1", cashierZero.getId(), start, end);

        assertThat(summary).isNotNull();
        assertThat(summary.getReturnCount()).isEqualTo(0L);
        assertThat(summary.getTotalReturnAmount()).isEqualByComparingTo("0.00");
        assertThat(summary.getNetRefundAmount()).isEqualByComparingTo("0.00");
        assertThat(summary.getAdditionalPaymentAmount()).isEqualByComparingTo("0.00");

        BigDecimal cashRefund = productReturnRepository.sumRefundsByMethodAndProcessedBy(
                "pg-repo-tenant-1", "CASH", cashierZero.getId(), start, end);
        assertThat(cashRefund).isNotNull();
        assertThat(cashRefund).isEqualByComparingTo("0.00");

        BigDecimal upiRefund = productReturnRepository.sumRefundsByMethodAndProcessedBy(
                "pg-repo-tenant-1", "UPI", cashierZero.getId(), start, end);
        assertThat(upiRefund).isNotNull();
        assertThat(upiRefund).isEqualByComparingTo("0.00");

        BigDecimal cashAdd = productReturnRepository.sumExchangeAdditionsByMethodAndProcessedBy(
                "pg-repo-tenant-1", "CASH", cashierZero.getId(), start, end);
        assertThat(cashAdd).isNotNull();
        assertThat(cashAdd).isEqualByComparingTo("0.00");

        BigDecimal upiAdd = productReturnRepository.sumExchangeAdditionsByMethodAndProcessedBy(
                "pg-repo-tenant-1", "UPI", cashierZero.getId(), start, end);
        assertThat(upiAdd).isNotNull();
        assertThat(upiAdd).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("Verify null start and end dates operate as unbounded queries")
    void testUnboundedDateQueries() {
        createReturn("pg-repo-tenant-1", cashierA, sale1, "RETURN",
                new BigDecimal("150.00"), new BigDecimal("150.00"), "CASH", BigDecimal.ZERO, null);

        entityManager.flush();
        entityManager.clear();

        ReturnSummaryProjection summary = productReturnRepository.aggregateReturnSummaryByProcessedBy(
                "pg-repo-tenant-1", cashierA.getId(), null, null);

        assertThat(summary).isNotNull();
        assertThat(summary.getReturnCount()).isGreaterThanOrEqualTo(1L);

        BigDecimal cashRefund = productReturnRepository.sumRefundsByMethodAndProcessedBy(
                "pg-repo-tenant-1", "CASH", cashierA.getId(), null, null);
        assertThat(cashRefund).isGreaterThanOrEqualTo(new BigDecimal("150.00"));
    }

    @Test
    @DisplayName("Phase 5.2: Verify PostgreSQL queries for salesperson sales, origin return, and workload attribution")
    void testSalespersonPerformanceAndAttributionQueries() {
        // Cashier B processes a return for a sale originally made by Cashier A
        createReturn("pg-repo-tenant-1", cashierB, sale1, "RETURN",
                new BigDecimal("600.00"), new BigDecimal("600.00"), "CASH", BigDecimal.ZERO, null);

        entityManager.flush();
        entityManager.clear();

        // 1. Salesperson Sales query for Tenant 1
        var salesList = saleRepository.aggregateSalespersonSales("pg-repo-tenant-1", null, null, null);
        assertThat(salesList).isNotEmpty();
        var staffASale = salesList.stream().filter(s -> cashierA.getId().equals(s.getStaffId())).findFirst().orElse(null);
        assertThat(staffASale).isNotNull();
        assertThat(staffASale.getGrossBilling()).isEqualByComparingTo("5000.00");

        // Tenant 2 data (Cashier C) must not appear in Tenant 1 query
        boolean hasTenant2Staff = salesList.stream().anyMatch(s -> cashierC.getId().equals(s.getStaffId()));
        assertThat(hasTenant2Staff).isFalse();

        // 2. Sales-Origin Returns query: must attribute to Cashier A (original seller)
        var originReturns = productReturnRepository.aggregateSalesOriginReturns("pg-repo-tenant-1", null, null, null);
        assertThat(originReturns).isNotEmpty();
        var originRetA = originReturns.stream().filter(r -> cashierA.getId().equals(r.getStaffId())).findFirst().orElse(null);
        assertThat(originRetA).isNotNull();
        assertThat(originRetA.getReturnCount()).isGreaterThanOrEqualTo(1L);
        assertThat(originRetA.getNetRefundAmount()).isEqualByComparingTo("600.00");

        // 3. Return-Processing Workload query: must attribute to Cashier B (who processed at counter)
        var workloads = productReturnRepository.aggregateStaffReturnWorkload("pg-repo-tenant-1", null, null, null);
        assertThat(workloads).isNotEmpty();
        var workloadB = workloads.stream().filter(w -> cashierB.getId().equals(w.getProcessedById())).findFirst().orElse(null);
        assertThat(workloadB).isNotNull();
        assertThat(workloadB.getProcessedCount()).isGreaterThanOrEqualTo(1L);
        assertThat(workloadB.getNetRefundAmount()).isEqualByComparingTo("600.00");
    }

    @Test
    @DisplayName("Phase 5.2.1: November Sales with December Returns - Cohort Attribution vs Counter Workload Isolation")
    void testNovemberSalesWithDecemberReturns_CohortVsWorkload() {
        Instant novStart = Instant.parse("2025-11-01T00:00:00Z");
        Instant novEnd = Instant.parse("2025-12-01T00:00:00Z");
        Instant decStart = Instant.parse("2025-12-01T00:00:00Z");
        Instant decEnd = Instant.parse("2026-01-01T00:00:00Z");

        // 1. Create a sale sold by Cashier A in November
        Sale novSale = saleRepository.save(Sale.builder()
                .tenantId("pg-repo-tenant-1")
                .saleNumber("SALE-NOV-" + UUID.randomUUID().toString().substring(0, 6))
                .publicAccessToken(UUID.randomUUID().toString())
                .salesperson(cashierA)
                .salespersonName("Cashier Alpha")
                .subtotal(new BigDecimal("8000.00"))
                .taxRate(BigDecimal.ZERO)
                .taxAmount(BigDecimal.ZERO)
                .discountPercentage(BigDecimal.ZERO)
                .discountAmount(BigDecimal.ZERO)
                .grandTotal(new BigDecimal("8000.00"))
                .paidAmount(new BigDecimal("8000.00"))
                .paymentStatus("COMPLETED")
                .build());

        entityManager.flush();
        entityManager.createNativeQuery("UPDATE sales SET created_at = :dt WHERE id = :id")
                .setParameter("dt", novStart.plus(Duration.ofDays(10)))
                .setParameter("id", novSale.getId())
                .executeUpdate();

        // 2. Create a return on that sale processed by Cashier B in December
        ProductReturn decReturn = createReturn("pg-repo-tenant-1", cashierB, novSale, "RETURN",
                new BigDecimal("1200.00"), new BigDecimal("1200.00"), "CASH", BigDecimal.ZERO, null);

        entityManager.flush();
        entityManager.createNativeQuery("UPDATE returns SET created_at = :dt WHERE id = :id")
                .setParameter("dt", decStart.plus(Duration.ofDays(5)))
                .setParameter("id", decReturn.getId())
                .executeUpdate();

        entityManager.flush();
        entityManager.clear();

        // =========================================================================
        // NOVEMBER REPORT VIEW:
        // Salesperson A sold in November. Return belongs to November Sales Cohort.
        // Counter Workload in November must be 0 for Cashier B (return happened in Dec).
        // =========================================================================

        var novSales = saleRepository.aggregateSalespersonSales("pg-repo-tenant-1", cashierA.getId(), novStart, novEnd);
        assertThat(novSales).isNotEmpty();
        assertThat(novSales.get(0).getGrossBilling()).isEqualByComparingTo("8000.00");

        var novCohortReturns = productReturnRepository.aggregateSalesOriginReturns("pg-repo-tenant-1", cashierA.getId(), novStart, novEnd);
        assertThat(novCohortReturns).isNotEmpty();
        assertThat(novCohortReturns.get(0).getReturnCount()).isEqualTo(1L);
        assertThat(novCohortReturns.get(0).getNetRefundAmount()).isEqualByComparingTo("1200.00");

        var novWorkloadB = productReturnRepository.aggregateStaffReturnWorkload("pg-repo-tenant-1", cashierB.getId(), novStart, novEnd);
        assertThat(novWorkloadB).isEmpty();

        // =========================================================================
        // DECEMBER REPORT VIEW:
        // Salesperson A sold 0 in December. December Sales Cohort Returns = 0.
        // Counter Workload in December belongs to Cashier B (processed return in Dec).
        // =========================================================================

        var decSales = saleRepository.aggregateSalespersonSales("pg-repo-tenant-1", cashierA.getId(), decStart, decEnd);
        assertThat(decSales).isEmpty();

        var decCohortReturns = productReturnRepository.aggregateSalesOriginReturns("pg-repo-tenant-1", cashierA.getId(), decStart, decEnd);
        assertThat(decCohortReturns).isEmpty();

        var decWorkloadB = productReturnRepository.aggregateStaffReturnWorkload("pg-repo-tenant-1", cashierB.getId(), decStart, decEnd);
        assertThat(decWorkloadB).isNotEmpty();
        assertThat(decWorkloadB.get(0).getProcessedCount()).isEqualTo(1L);
        assertThat(decWorkloadB.get(0).getNetRefundAmount()).isEqualByComparingTo("1200.00");

        // =========================================================================
        // WORKLOAD DATA ISOLATION:
        // Cashier A requesting Cashier A workload in December returns EMPTY (Staff A never sees Staff B workload)
        // =========================================================================
        var decWorkloadA = productReturnRepository.aggregateStaffReturnWorkload("pg-repo-tenant-1", cashierA.getId(), decStart, decEnd);
        assertThat(decWorkloadA).isEmpty();

        // Tenant-wide workload (Shop Owner query with null processedById) returns Cashier B
        var tenantWideWorkload = productReturnRepository.aggregateStaffReturnWorkload("pg-repo-tenant-1", null, decStart, decEnd);
        assertThat(tenantWideWorkload).isNotEmpty();
        assertThat(tenantWideWorkload.stream().anyMatch(w -> cashierB.getId().equals(w.getProcessedById()))).isTrue();
    }
}
