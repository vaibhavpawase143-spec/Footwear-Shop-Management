package com.footwear.saas.modules.reports.repository;

import com.footwear.saas.modules.reports.dto.TenantConsolidationRowDto;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

/**
 * Read-only database-level aggregation repository for SUPER_ADMIN cross-tenant consolidation (Option A, V28 frozen).
 * Uses isolated per-domain GROUP BY queries per tenant to prevent Cartesian duplication and avoid entity hydration.
 */
@Repository
public class PlatformConsolidationRepository {

    @PersistenceContext
    private EntityManager entityManager;

    @SuppressWarnings("unchecked")
    public List<TenantConsolidationRowDto> aggregateAcrossActiveTenants(
            List<String> tenantIdsFilter,
            Instant startDate,
            Instant endDate
    ) {
        boolean hasFilter = tenantIdsFilter != null && !tenantIdsFilter.isEmpty();

        // 1. Active tenants + sales summary (one row per active tenant)
        String salesSql = """
            SELECT
                t.id,
                t.name,
                t.subdomain,
                t.city,
                t.state,
                t.currency,
                COUNT(s.id) AS invoice_count,
                COALESCE(SUM(s.subtotal), 0) AS gross_billing,
                COALESCE(SUM(s.discount_amount), 0) AS discounts,
                COALESCE(SUM(s.grand_total), 0) AS net_billing,
                COALESCE(SUM(s.paid_amount), 0) AS collections
            FROM tenants t
            LEFT JOIN sales s
              ON s.tenant_id = t.id
             AND UPPER(COALESCE(s.payment_status, '')) != 'CANCELLED'
             AND s.created_at >= :startDate
             AND s.created_at < :endDate
            WHERE UPPER(COALESCE(t.status, '')) = 'ACTIVE'
            """ + (hasFilter ? " AND t.id IN (:tenantIds) " : "") + """
            GROUP BY t.id, t.name, t.subdomain, t.city, t.state, t.currency
            ORDER BY t.name ASC
            """;

        Query sq = entityManager.createNativeQuery(salesSql);
        sq.setParameter("startDate", startDate);
        sq.setParameter("endDate", endDate);
        if (hasFilter) {
            sq.setParameter("tenantIds", tenantIdsFilter);
        }

        List<Object[]> salesRows = sq.getResultList();
        if (salesRows.isEmpty()) {
            return Collections.emptyList();
        }

        Map<String, TenantConsolidationRowDto> rowMap = new LinkedHashMap<>();
        List<String> matchedIds = new ArrayList<>(salesRows.size());

        for (Object[] arr : salesRows) {
            String tid = str(arr[0]);
            matchedIds.add(tid);
            rowMap.put(tid, TenantConsolidationRowDto.builder()
                    .tenantId(tid)
                    .tenantName(str(arr[1]))
                    .subdomain(str(arr[2]))
                    .city(arr[3] != null ? arr[3].toString() : null)
                    .state(arr[4] != null ? arr[4].toString() : null)
                    .currency(arr[5] != null ? arr[5].toString() : "INR")
                    .invoiceCount(toLong(arr[6]))
                    .grossBilling(toBigDecimal(arr[7]))
                    .discounts(toBigDecimal(arr[8]))
                    .netBilling(toBigDecimal(arr[9]))
                    .collections(toBigDecimal(arr[10]))
                    .unitsSold(0L)
                    .returnsRefund(BigDecimal.ZERO)
                    .outstandingUdhari(BigDecimal.ZERO)
                    .stockUnits(0L)
                    .stockRetailValuation(BigDecimal.ZERO)
                    .build());
        }

        // 2. Units sold per tenant (separate query prevents Cartesian inflation of sales totals)
        String unitsSql = """
            SELECT si.tenant_id, COALESCE(SUM(si.quantity), 0)
            FROM sale_items si
            JOIN sales s ON si.sale_id = s.id AND si.tenant_id = s.tenant_id
            WHERE si.tenant_id IN (:tenantIds)
              AND UPPER(COALESCE(s.payment_status, '')) != 'CANCELLED'
              AND s.created_at >= :startDate
              AND s.created_at < :endDate
            GROUP BY si.tenant_id
            """;
        Query uq = entityManager.createNativeQuery(unitsSql);
        uq.setParameter("tenantIds", matchedIds);
        uq.setParameter("startDate", startDate);
        uq.setParameter("endDate", endDate);
        for (Object[] arr : (List<Object[]>) uq.getResultList()) {
            TenantConsolidationRowDto dto = rowMap.get(str(arr[0]));
            if (dto != null) {
                dto.setUnitsSold(toLong(arr[1]));
            }
        }

        // 3. Returns refund per tenant
        String returnsSql = """
            SELECT r.tenant_id, COALESCE(SUM(r.net_refund_amount), 0)
            FROM returns r
            WHERE r.tenant_id IN (:tenantIds)
              AND r.created_at >= :startDate
              AND r.created_at < :endDate
            GROUP BY r.tenant_id
            """;
        Query rq = entityManager.createNativeQuery(returnsSql);
        rq.setParameter("tenantIds", matchedIds);
        rq.setParameter("startDate", startDate);
        rq.setParameter("endDate", endDate);
        for (Object[] arr : (List<Object[]>) rq.getResultList()) {
            TenantConsolidationRowDto dto = rowMap.get(str(arr[0]));
            if (dto != null) {
                dto.setReturnsRefund(toBigDecimal(arr[1]));
            }
        }

        // 4. Outstanding Udhari per tenant (current snapshot of positive customer balances)
        String udhariSql = """
            SELECT c.tenant_id, COALESCE(SUM(CASE WHEN c.current_balance > 0 THEN c.current_balance ELSE 0 END), 0)
            FROM customers c
            WHERE c.tenant_id IN (:tenantIds)
            GROUP BY c.tenant_id
            """;
        Query cq = entityManager.createNativeQuery(udhariSql);
        cq.setParameter("tenantIds", matchedIds);
        for (Object[] arr : (List<Object[]>) cq.getResultList()) {
            TenantConsolidationRowDto dto = rowMap.get(str(arr[0]));
            if (dto != null) {
                dto.setOutstandingUdhari(toBigDecimal(arr[1]));
            }
        }

        // 5. Inventory stock units & retail valuation per tenant
        String invSql = """
            SELECT i.tenant_id,
                   COALESCE(SUM(i.quantity), 0),
                   COALESCE(SUM(i.quantity * pv.selling_price), 0)
            FROM inventory i
            JOIN product_variants pv ON i.variant_id = pv.id
            WHERE i.tenant_id IN (:tenantIds)
            GROUP BY i.tenant_id
            """;
        Query iq = entityManager.createNativeQuery(invSql);
        iq.setParameter("tenantIds", matchedIds);
        for (Object[] arr : (List<Object[]>) iq.getResultList()) {
            TenantConsolidationRowDto dto = rowMap.get(str(arr[0]));
            if (dto != null) {
                dto.setStockUnits(toLong(arr[1]));
                dto.setStockRetailValuation(toBigDecimal(arr[2]));
            }
        }

        return new ArrayList<>(rowMap.values());
    }

    public int countAllActiveTenants() {
        Object res = entityManager.createNativeQuery(
                "SELECT COUNT(id) FROM tenants WHERE UPPER(COALESCE(status, '')) = 'ACTIVE'"
        ).getSingleResult();
        return (int) toLong(res);
    }

    private static String str(Object o) {
        return o != null ? o.toString() : "";
    }

    private static long toLong(Object o) {
        if (o == null) return 0L;
        if (o instanceof Number n) return n.longValue();
        return Long.parseLong(o.toString());
    }

    private static BigDecimal toBigDecimal(Object o) {
        if (o == null) return BigDecimal.ZERO;
        if (o instanceof BigDecimal bd) return bd;
        if (o instanceof Number n) return BigDecimal.valueOf(n.doubleValue());
        return new BigDecimal(o.toString());
    }
}
