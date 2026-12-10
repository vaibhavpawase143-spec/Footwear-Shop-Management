package com.footwear.saas.modules.reports.repository;

import com.footwear.saas.modules.reports.dto.LocationConsolidationDto.LocationConsolidationRowDto;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Repository
public class LocationConsolidationRepository {

    @PersistenceContext
    private EntityManager em;

    @SuppressWarnings("unchecked")
    public List<LocationConsolidationRowDto> aggregateByLocation(
            String tenantId,
            Instant startDate,
            Instant endDate,
            Long filterLocationId
    ) {
        String sql = """
                WITH loc_sales AS (
                    SELECT
                        s.location_id,
                        COUNT(s.id) AS invoice_count,
                        COALESCE(SUM(s.subtotal), 0) AS gross_billing,
                        COALESCE(SUM(s.grand_total), 0) AS net_billing,
                        COALESCE(SUM(s.paid_amount), 0) AS collections
                    FROM sales s
                    WHERE s.tenant_id = :tenantId
                      AND s.created_at >= :startDate
                      AND s.created_at < :endDate
                      AND UPPER(COALESCE(s.payment_status, '')) <> 'CANCELLED'
                    GROUP BY s.location_id
                ),
                loc_units AS (
                    SELECT
                        s.location_id,
                        COALESCE(SUM(si.quantity), 0) AS units_sold
                    FROM sales s
                    JOIN sale_items si ON si.sale_id = s.id AND si.tenant_id = s.tenant_id
                    WHERE s.tenant_id = :tenantId
                      AND s.created_at >= :startDate
                      AND s.created_at < :endDate
                      AND UPPER(COALESCE(s.payment_status, '')) <> 'CANCELLED'
                    GROUP BY s.location_id
                ),
                loc_returns AS (
                    SELECT
                        r.processed_location_id AS location_id,
                        COALESCE(SUM(r.net_refund_amount), 0) AS returns_refund
                    FROM returns r
                    WHERE r.tenant_id = :tenantId
                      AND r.created_at >= :startDate
                      AND r.created_at < :endDate
                    GROUP BY r.processed_location_id
                ),
                loc_inv AS (
                    SELECT
                        i.location_id,
                        COALESCE(SUM(i.quantity), 0) AS stock_units,
                        COALESCE(SUM(i.quantity * COALESCE(pv.selling_price, 0)), 0) AS stock_valuation
                    FROM inventory i
                    JOIN product_variants pv ON pv.id = i.variant_id AND pv.tenant_id = i.tenant_id
                    WHERE i.tenant_id = :tenantId
                    GROUP BY i.location_id
                ),
                loc_trf_out AS (
                    SELECT
                        st.source_location_id AS location_id,
                        COALESCE(SUM(sti.quantity), 0) AS in_transit_out
                    FROM stock_transfers st
                    JOIN stock_transfer_items sti ON sti.transfer_id = st.id AND sti.tenant_id = st.tenant_id
                    WHERE st.tenant_id = :tenantId
                      AND st.status = 'IN_TRANSIT'
                    GROUP BY st.source_location_id
                ),
                loc_trf_in AS (
                    SELECT
                        st.destination_location_id AS location_id,
                        COALESCE(SUM(sti.quantity), 0) AS in_transit_in
                    FROM stock_transfers st
                    JOIN stock_transfer_items sti ON sti.transfer_id = st.id AND sti.tenant_id = st.tenant_id
                    WHERE st.tenant_id = :tenantId
                      AND st.status = 'IN_TRANSIT'
                    GROUP BY st.destination_location_id
                )
                SELECT
                    l.id,
                    l.code,
                    l.name,
                    l.location_type,
                    l.is_default,
                    COALESCE(ls.invoice_count, 0),
                    COALESCE(lu.units_sold, 0),
                    COALESCE(ls.gross_billing, 0),
                    COALESCE(ls.net_billing, 0),
                    COALESCE(ls.collections, 0),
                    COALESCE(lr.returns_refund, 0),
                    COALESCE(li.stock_units, 0),
                    COALESCE(li.stock_valuation, 0),
                    COALESCE(lto.in_transit_out, 0),
                    COALESCE(lti.in_transit_in, 0)
                FROM locations l
                LEFT JOIN loc_sales ls ON ls.location_id = l.id
                LEFT JOIN loc_units lu ON lu.location_id = l.id
                LEFT JOIN loc_returns lr ON lr.location_id = l.id
                LEFT JOIN loc_inv li ON li.location_id = l.id
                LEFT JOIN loc_trf_out lto ON lto.location_id = l.id
                LEFT JOIN loc_trf_in lti ON lti.location_id = l.id
                WHERE l.tenant_id = :tenantId
                  AND l.is_active = TRUE
                """ + (filterLocationId != null ? "  AND l.id = :filterLocationId\n" : "") + """
                ORDER BY l.is_default DESC, l.id ASC
                """;

        Query q = em.createNativeQuery(sql);
        q.setParameter("tenantId", tenantId);
        q.setParameter("startDate", Timestamp.from(startDate));
        q.setParameter("endDate", Timestamp.from(endDate));
        if (filterLocationId != null) {
            q.setParameter("filterLocationId", filterLocationId);
        }

        List<Object[]> rawRows = q.getResultList();
        List<LocationConsolidationRowDto> rows = new ArrayList<>(rawRows.size());
        for (Object[] r : rawRows) {
            rows.add(LocationConsolidationRowDto.builder()
                    .locationId(((Number) r[0]).longValue())
                    .code((String) r[1])
                    .name((String) r[2])
                    .locationType((String) r[3])
                    .isDefault(Boolean.TRUE.equals(r[4]))
                    .invoiceCount(((Number) r[5]).longValue())
                    .unitsSold(((Number) r[6]).longValue())
                    .grossBilling(toBd(r[7]))
                    .netBilling(toBd(r[8]))
                    .collections(toBd(r[9]))
                    .returnsRefund(toBd(r[10]))
                    .stockUnits(((Number) r[11]).longValue())
                    .stockRetailValuation(toBd(r[12]))
                    .inTransitOutUnits(((Number) r[13]).longValue())
                    .inTransitInUnits(((Number) r[14]).longValue())
                    .build());
        }
        return rows;
    }

    private BigDecimal toBd(Object val) {
        if (val == null) return BigDecimal.ZERO;
        if (val instanceof BigDecimal bd) return bd;
        return new BigDecimal(val.toString());
    }
}
