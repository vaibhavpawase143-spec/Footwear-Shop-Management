package com.footwear.saas.modules.reports.repository;

import com.footwear.saas.modules.reports.dto.CustomReportDimension;
import com.footwear.saas.modules.reports.dto.CustomReportMetric;
import com.footwear.saas.modules.reports.dto.DateGroupingInterval;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Repository
public class CustomReportRepository {

    private static final Logger log = LoggerFactory.getLogger(CustomReportRepository.class);

    @PersistenceContext
    private EntityManager entityManager;

    public static class AggregateRow {
        private final Map<String, String> dimensionValues = new LinkedHashMap<>();
        private final Map<CustomReportMetric, Object> metricValues = new EnumMap<>(CustomReportMetric.class);

        public void setDimension(String name, String value) {
            dimensionValues.put(name, value != null ? value : "-");
        }

        public String getDimension(String name) {
            return dimensionValues.get(name);
        }

        public Map<String, String> getDimensions() {
            return dimensionValues;
        }

        public void setMetric(CustomReportMetric metric, Object value) {
            metricValues.put(metric, value);
        }

        public Object getMetric(CustomReportMetric metric) {
            return metricValues.get(metric);
        }

        public Map<CustomReportMetric, Object> getMetrics() {
            return metricValues;
        }
    }

    /**
     * Executes database-level aggregation query based on whitelisted dimensions and metrics.
     */
    public List<AggregateRow> executeAggregation(
            String tenantId,
            List<CustomReportDimension> dimensions,
            Set<CustomReportMetric> metrics,
            DateGroupingInterval interval,
            Instant startDate,
            Instant endDate
    ) {
        return executeAggregation(tenantId, dimensions, metrics, interval, startDate, endDate, null);
    }

    /**
     * Executes database-level aggregation query with an optional database-side row bound (e.g., MAX_EXPORT_ROWS + 1).
     */
    @SuppressWarnings("unchecked")
    public List<AggregateRow> executeAggregation(
            String tenantId,
            List<CustomReportDimension> dimensions,
            Set<CustomReportMetric> metrics,
            DateGroupingInterval interval,
            Instant startDate,
            Instant endDate,
            Integer maxRows
    ) {
        boolean hasBrandOrCategory = dimensions.contains(CustomReportDimension.BRAND) || dimensions.contains(CustomReportDimension.CATEGORY);
        boolean hasPaymentMode = dimensions.contains(CustomReportDimension.PAYMENT_MODE);

        if (hasPaymentMode) {
            return executePaymentLevelAggregation(tenantId, dimensions, metrics, interval, startDate, endDate, maxRows);
        } else if (hasBrandOrCategory) {
            return executeMerchandiseLevelAggregation(tenantId, dimensions, metrics, interval, startDate, endDate, maxRows);
        } else {
            return executeInvoiceLevelAggregation(tenantId, dimensions, metrics, interval, startDate, endDate, maxRows);
        }
    }

    // =========================================================================
    // 1. INVOICE-LEVEL AGGREGATION (DATE, SALESPERSON, DATE + SALESPERSON)
    // =========================================================================

    @SuppressWarnings("unchecked")
    private List<AggregateRow> executeInvoiceLevelAggregation(
            String tenantId,
            List<CustomReportDimension> dimensions,
            Set<CustomReportMetric> metrics,
            DateGroupingInterval interval,
            Instant startDate,
            Instant endDate,
            Integer maxRows
    ) {
        String dateFormat = interval.getFormatPattern();
        StringBuilder selectClause = new StringBuilder();
        StringBuilder groupByClause = new StringBuilder();

        List<String> dimCols = new ArrayList<>();
        int colIdx = 0;

        for (CustomReportDimension d : dimensions) {
            if (colIdx > 0) {
                selectClause.append(", ");
                groupByClause.append(", ");
            }
            if (d == CustomReportDimension.DATE) {
                selectClause.append("TO_CHAR(s.created_at AT TIME ZONE 'Asia/Kolkata', '").append(dateFormat).append("')");
                groupByClause.append("TO_CHAR(s.created_at AT TIME ZONE 'Asia/Kolkata', '").append(dateFormat).append("')");
                dimCols.add("Date");
            } else if (d == CustomReportDimension.SALESPERSON) {
                selectClause.append("COALESCE(s.salesperson_name, 'System / Unassigned')");
                groupByClause.append("COALESCE(s.salesperson_name, 'System / Unassigned')");
                dimCols.add("Salesperson");
            } else if (d == CustomReportDimension.LOCATION) {
                selectClause.append("COALESCE(l.name, 'Main Store')");
                groupByClause.append("COALESCE(l.name, 'Main Store')");
                dimCols.add("Location");
            }
            colIdx++;
        }

        String sql = """
            SELECT
                %s,
                COUNT(s.id) AS invoice_count,
                COALESCE(SUM(s.subtotal), 0) AS gross_billing,
                COALESCE(SUM(s.discount_amount), 0) AS discount_amount,
                COALESCE(SUM(s.grand_total), 0) AS net_billing,
                COALESCE(SUM(s.subtotal - s.discount_amount), 0) AS taxable_value,
                COALESCE(SUM(s.tax_amount), 0) AS tax_amount,
                COALESCE(SUM(s.paid_amount), 0) AS collections,
                COALESCE(SUM(s.due_amount), 0) AS due_amount
            FROM sales s
            LEFT JOIN users sp ON s.salesperson_id = sp.id
            LEFT JOIN locations l ON l.id = s.location_id AND l.tenant_id = s.tenant_id
            WHERE s.tenant_id = :tenantId
              AND UPPER(COALESCE(s.payment_status, '')) != 'CANCELLED'
              AND s.created_at >= :startDate
              AND s.created_at < :endDate
            GROUP BY %s
            ORDER BY %s ASC
        """.formatted(selectClause, groupByClause, groupByClause);

        Query q = entityManager.createNativeQuery(sql);
        q.setParameter("tenantId", tenantId);
        q.setParameter("startDate", startDate);
        q.setParameter("endDate", endDate);
        if (maxRows != null && maxRows > 0) {
            q.setMaxResults(maxRows);
        }

        List<Object[]> rawList = q.getResultList();
        List<AggregateRow> rows = new ArrayList<>(rawList.size());
        Map<String, AggregateRow> rowKeyMap = new LinkedHashMap<>();

        int numDims = dimensions.size();

        for (Object item : rawList) {
            Object[] arr = item instanceof Object[] ? (Object[]) item : new Object[]{item};
            AggregateRow row = new AggregateRow();

            StringBuilder keyBuilder = new StringBuilder();
            for (int i = 0; i < numDims; i++) {
                String val = arr[i] != null ? arr[i].toString() : "-";
                row.setDimension(dimCols.get(i), val);
                keyBuilder.append(val).append("|");
            }

            int mIdx = numDims;
            row.setMetric(CustomReportMetric.INVOICE_COUNT, toLong(arr[mIdx++]));
            row.setMetric(CustomReportMetric.GROSS_BILLING, toBigDecimal(arr[mIdx++]));
            row.setMetric(CustomReportMetric.DISCOUNT_AMOUNT, toBigDecimal(arr[mIdx++]));
            row.setMetric(CustomReportMetric.NET_BILLING, toBigDecimal(arr[mIdx++]));
            row.setMetric(CustomReportMetric.TAXABLE_VALUE, toBigDecimal(arr[mIdx++]));
            row.setMetric(CustomReportMetric.TAX_AMOUNT, toBigDecimal(arr[mIdx++]));
            row.setMetric(CustomReportMetric.COLLECTIONS, toBigDecimal(arr[mIdx++]));
            row.setMetric(CustomReportMetric.DUE_AMOUNT, toBigDecimal(arr[mIdx]));

            // Default units sold to 0, will be enriched if requested
            row.setMetric(CustomReportMetric.UNITS_SOLD, 0L);

            rows.add(row);
            rowKeyMap.put(keyBuilder.toString(), row);
        }

        // If UNITS_SOLD is requested, query sale_items separately to prevent Cartesian duplication
        // Skip secondary enrichment if bounded export already hit overflow sentinel (maxRows)
        if (metrics.contains(CustomReportMetric.UNITS_SOLD) && !rows.isEmpty()
                && (maxRows == null || rows.size() < maxRows)) {
            enrichInvoiceLevelUnitsSold(tenantId, dimensions, interval, startDate, endDate, rowKeyMap);
        }

        return rows;
    }

    @SuppressWarnings("unchecked")
    private void enrichInvoiceLevelUnitsSold(
            String tenantId,
            List<CustomReportDimension> dimensions,
            DateGroupingInterval interval,
            Instant startDate,
            Instant endDate,
            Map<String, AggregateRow> rowKeyMap
    ) {
        String dateFormat = interval.getFormatPattern();
        StringBuilder selectClause = new StringBuilder();
        StringBuilder groupByClause = new StringBuilder();

        int colIdx = 0;
        for (CustomReportDimension d : dimensions) {
            if (colIdx > 0) {
                selectClause.append(", ");
                groupByClause.append(", ");
            }
            if (d == CustomReportDimension.DATE) {
                selectClause.append("TO_CHAR(s.created_at AT TIME ZONE 'Asia/Kolkata', '").append(dateFormat).append("')");
                groupByClause.append("TO_CHAR(s.created_at AT TIME ZONE 'Asia/Kolkata', '").append(dateFormat).append("')");
            } else if (d == CustomReportDimension.SALESPERSON) {
                selectClause.append("COALESCE(s.salesperson_name, 'System / Unassigned')");
                groupByClause.append("COALESCE(s.salesperson_name, 'System / Unassigned')");
            } else if (d == CustomReportDimension.LOCATION) {
                selectClause.append("COALESCE(l.name, 'Main Store')");
                groupByClause.append("COALESCE(l.name, 'Main Store')");
            }
            colIdx++;
        }

        String sql = """
            SELECT
                %s,
                COALESCE(SUM(si.quantity), 0) AS units_sold
            FROM sale_items si
            JOIN sales s ON si.sale_id = s.id
            LEFT JOIN users sp ON s.salesperson_id = sp.id
            LEFT JOIN locations l ON l.id = s.location_id AND l.tenant_id = s.tenant_id
            WHERE si.tenant_id = :tenantId
              AND s.tenant_id = :tenantId
              AND UPPER(COALESCE(s.payment_status, '')) != 'CANCELLED'
              AND s.created_at >= :startDate
              AND s.created_at < :endDate
            GROUP BY %s
        """.formatted(selectClause, groupByClause);

        Query q = entityManager.createNativeQuery(sql);
        q.setParameter("tenantId", tenantId);
        q.setParameter("startDate", startDate);
        q.setParameter("endDate", endDate);

        List<Object[]> rawList = q.getResultList();
        int numDims = dimensions.size();

        for (Object item : rawList) {
            Object[] arr = item instanceof Object[] ? (Object[]) item : new Object[]{item};
            StringBuilder keyBuilder = new StringBuilder();
            for (int i = 0; i < numDims; i++) {
                String val = arr[i] != null ? arr[i].toString() : "-";
                keyBuilder.append(val).append("|");
            }
            AggregateRow row = rowKeyMap.get(keyBuilder.toString());
            if (row != null) {
                row.setMetric(CustomReportMetric.UNITS_SOLD, toLong(arr[numDims]));
            }
        }
    }

    // =========================================================================
    // 2. MERCHANDISE-LEVEL AGGREGATION (BRAND, CATEGORY, BRAND + CATEGORY, etc.)
    // =========================================================================

    @SuppressWarnings("unchecked")
    private List<AggregateRow> executeMerchandiseLevelAggregation(
            String tenantId,
            List<CustomReportDimension> dimensions,
            Set<CustomReportMetric> metrics,
            DateGroupingInterval interval,
            Instant startDate,
            Instant endDate,
            Integer maxRows
    ) {
        String dateFormat = interval.getFormatPattern();
        StringBuilder selectClause = new StringBuilder();
        StringBuilder groupByClause = new StringBuilder();

        List<String> dimCols = new ArrayList<>();
        int colIdx = 0;

        for (CustomReportDimension d : dimensions) {
            if (colIdx > 0) {
                selectClause.append(", ");
                groupByClause.append(", ");
            }
            if (d == CustomReportDimension.BRAND) {
                selectClause.append("COALESCE(b.name, 'Unbranded')");
                groupByClause.append("COALESCE(b.name, 'Unbranded')");
                dimCols.add("Brand");
            } else if (d == CustomReportDimension.CATEGORY) {
                selectClause.append("COALESCE(c.name, 'General')");
                groupByClause.append("COALESCE(c.name, 'General')");
                dimCols.add("Category");
            } else if (d == CustomReportDimension.DATE) {
                selectClause.append("TO_CHAR(s.created_at AT TIME ZONE 'Asia/Kolkata', '").append(dateFormat).append("')");
                groupByClause.append("TO_CHAR(s.created_at AT TIME ZONE 'Asia/Kolkata', '").append(dateFormat).append("')");
                dimCols.add("Date");
            } else if (d == CustomReportDimension.SALESPERSON) {
                selectClause.append("COALESCE(s.salesperson_name, 'System / Unassigned')");
                groupByClause.append("COALESCE(s.salesperson_name, 'System / Unassigned')");
                dimCols.add("Salesperson");
            } else if (d == CustomReportDimension.LOCATION) {
                selectClause.append("COALESCE(l.name, 'Main Store')");
                groupByClause.append("COALESCE(l.name, 'Main Store')");
                dimCols.add("Location");
            }
            colIdx++;
        }

        String sql = """
            SELECT
                %s,
                COUNT(DISTINCT s.id) AS invoice_count,
                COALESCE(SUM(si.quantity), 0) AS units_sold,
                COALESCE(SUM(si.unit_price * si.quantity), 0) AS gross_billing,
                COALESCE(SUM(si.discount_amount), 0) AS discount_amount,
                COALESCE(SUM(si.item_total), 0) AS net_billing
            FROM sale_items si
            JOIN sales s ON si.sale_id = s.id
            JOIN product_variants pv ON si.variant_id = pv.id
            JOIN products p ON pv.product_id = p.id
            LEFT JOIN brands b ON p.brand_id = b.id
            LEFT JOIN categories c ON p.category_id = c.id
            LEFT JOIN users sp ON s.salesperson_id = sp.id
            LEFT JOIN locations l ON l.id = s.location_id AND l.tenant_id = s.tenant_id
            WHERE si.tenant_id = :tenantId
              AND s.tenant_id = :tenantId
              AND UPPER(COALESCE(s.payment_status, '')) != 'CANCELLED'
              AND s.created_at >= :startDate
              AND s.created_at < :endDate
            GROUP BY %s
            ORDER BY %s ASC
        """.formatted(selectClause, groupByClause, groupByClause);

        Query q = entityManager.createNativeQuery(sql);
        q.setParameter("tenantId", tenantId);
        q.setParameter("startDate", startDate);
        q.setParameter("endDate", endDate);
        if (maxRows != null && maxRows > 0) {
            q.setMaxResults(maxRows);
        }

        List<Object[]> rawList = q.getResultList();
        List<AggregateRow> rows = new ArrayList<>(rawList.size());
        int numDims = dimensions.size();

        for (Object item : rawList) {
            Object[] arr = item instanceof Object[] ? (Object[]) item : new Object[]{item};
            AggregateRow row = new AggregateRow();

            for (int i = 0; i < numDims; i++) {
                row.setDimension(dimCols.get(i), arr[i] != null ? arr[i].toString() : "-");
            }

            int mIdx = numDims;
            row.setMetric(CustomReportMetric.INVOICE_COUNT, toLong(arr[mIdx++]));
            row.setMetric(CustomReportMetric.UNITS_SOLD, toLong(arr[mIdx++]));
            row.setMetric(CustomReportMetric.GROSS_BILLING, toBigDecimal(arr[mIdx++]));
            row.setMetric(CustomReportMetric.ITEM_DISCOUNT_AMOUNT, toBigDecimal(arr[mIdx++]));
            row.setMetric(CustomReportMetric.ITEM_NET_SALES, toBigDecimal(arr[mIdx]));

            rows.add(row);
        }

        return rows;
    }

    /**
     * Computes exact distinct completed invoice count for summary totals across potentially overlapping groups
     * (e.g., multi-brand invoices or split-tender CASH+UPI invoices).
     */
    public long countDistinctInvoices(
            String tenantId,
            List<CustomReportDimension> dimensions,
            Instant startDate,
            Instant endDate
    ) {
        boolean hasPaymentMode = dimensions.contains(CustomReportDimension.PAYMENT_MODE);
        boolean hasBrandOrCategory = dimensions.contains(CustomReportDimension.BRAND) || dimensions.contains(CustomReportDimension.CATEGORY);

        String sql;
        if (hasPaymentMode) {
            sql = """
                SELECT COUNT(DISTINCT s.id)
                FROM sale_payments p
                JOIN sales s ON p.sale_id = s.id
                WHERE p.tenant_id = :tenantId
                  AND s.tenant_id = :tenantId
                  AND UPPER(COALESCE(s.payment_status, '')) != 'CANCELLED'
                  AND s.created_at >= :startDate
                  AND s.created_at < :endDate
            """;
        } else if (hasBrandOrCategory) {
            sql = """
                SELECT COUNT(DISTINCT s.id)
                FROM sale_items si
                JOIN sales s ON si.sale_id = s.id
                WHERE si.tenant_id = :tenantId
                  AND s.tenant_id = :tenantId
                  AND UPPER(COALESCE(s.payment_status, '')) != 'CANCELLED'
                  AND s.created_at >= :startDate
                  AND s.created_at < :endDate
            """;
        } else {
            sql = """
                SELECT COUNT(s.id)
                FROM sales s
                WHERE s.tenant_id = :tenantId
                  AND UPPER(COALESCE(s.payment_status, '')) != 'CANCELLED'
                  AND s.created_at >= :startDate
                  AND s.created_at < :endDate
            """;
        }

        Query q = entityManager.createNativeQuery(sql);
        q.setParameter("tenantId", tenantId);
        q.setParameter("startDate", startDate);
        q.setParameter("endDate", endDate);
        return toLong(q.getSingleResult());
    }

    // =========================================================================
    // 3. PAYMENT-LEVEL AGGREGATION (PAYMENT_MODE, DATE + PAYMENT_MODE)
    // =========================================================================

    @SuppressWarnings("unchecked")
    private List<AggregateRow> executePaymentLevelAggregation(
            String tenantId,
            List<CustomReportDimension> dimensions,
            Set<CustomReportMetric> metrics,
            DateGroupingInterval interval,
            Instant startDate,
            Instant endDate,
            Integer maxRows
    ) {
        String dateFormat = interval.getFormatPattern();
        StringBuilder selectClause = new StringBuilder();
        StringBuilder groupByClause = new StringBuilder();

        List<String> dimCols = new ArrayList<>();
        int colIdx = 0;

        for (CustomReportDimension d : dimensions) {
            if (colIdx > 0) {
                selectClause.append(", ");
                groupByClause.append(", ");
            }
            if (d == CustomReportDimension.PAYMENT_MODE) {
                selectClause.append("p.payment_method");
                groupByClause.append("p.payment_method");
                dimCols.add("Payment Mode");
            } else if (d == CustomReportDimension.DATE) {
                selectClause.append("TO_CHAR(s.created_at AT TIME ZONE 'Asia/Kolkata', '").append(dateFormat).append("')");
                groupByClause.append("TO_CHAR(s.created_at AT TIME ZONE 'Asia/Kolkata', '").append(dateFormat).append("')");
                dimCols.add("Date");
            }
            colIdx++;
        }

        String sql = """
            SELECT
                %s,
                COUNT(DISTINCT s.id) AS invoice_count,
                COALESCE(SUM(p.amount), 0) AS collections
            FROM sale_payments p
            JOIN sales s ON p.sale_id = s.id
            WHERE p.tenant_id = :tenantId
              AND s.tenant_id = :tenantId
              AND UPPER(COALESCE(s.payment_status, '')) != 'CANCELLED'
              AND s.created_at >= :startDate
              AND s.created_at < :endDate
            GROUP BY %s
            ORDER BY %s ASC
        """.formatted(selectClause, groupByClause, groupByClause);

        Query q = entityManager.createNativeQuery(sql);
        q.setParameter("tenantId", tenantId);
        q.setParameter("startDate", startDate);
        q.setParameter("endDate", endDate);
        if (maxRows != null && maxRows > 0) {
            q.setMaxResults(maxRows);
        }

        List<Object[]> rawList = q.getResultList();
        List<AggregateRow> rows = new ArrayList<>(rawList.size());
        int numDims = dimensions.size();

        for (Object item : rawList) {
            Object[] arr = item instanceof Object[] ? (Object[]) item : new Object[]{item};
            AggregateRow row = new AggregateRow();

            for (int i = 0; i < numDims; i++) {
                row.setDimension(dimCols.get(i), arr[i] != null ? arr[i].toString() : "-");
            }

            int mIdx = numDims;
            row.setMetric(CustomReportMetric.INVOICE_COUNT, toLong(arr[mIdx++]));
            row.setMetric(CustomReportMetric.COLLECTIONS, toBigDecimal(arr[mIdx]));

            rows.add(row);
        }

        return rows;
    }

    private static Long toLong(Object obj) {
        if (obj == null) return 0L;
        if (obj instanceof Number num) return num.longValue();
        try {
            return Long.parseLong(obj.toString());
        } catch (Exception e) {
            return 0L;
        }
    }

    private static BigDecimal toBigDecimal(Object obj) {
        if (obj == null) return BigDecimal.ZERO;
        if (obj instanceof BigDecimal bd) return bd;
        if (obj instanceof Number num) return BigDecimal.valueOf(num.doubleValue());
        try {
            return new BigDecimal(obj.toString());
        } catch (Exception e) {
            return BigDecimal.ZERO;
        }
    }
}
