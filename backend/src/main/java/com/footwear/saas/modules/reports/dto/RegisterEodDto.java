package com.footwear.saas.modules.reports.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegisterEodDto {
    private String tenantId;
    private Instant periodStart;
    private Instant periodEnd;
    private String cashierStaffName; // null if store-wide

    // Tender-wise collections
    @Builder.Default
    private List<TenderCollectionSummary> tenders = new ArrayList<>();

    // High level summary
    private BigDecimal totalPosCollections;
    private BigDecimal totalUdhariSettlements;
    private BigDecimal totalExchangeAdditionalCollected;
    private BigDecimal totalGrossInflow;

    private BigDecimal totalCashRefundsDisbursed;
    private BigDecimal totalUpiRefundsDisbursed;
    private BigDecimal totalRefundsDisbursed;
    private BigDecimal totalRecordedReturnAmount; // Total inventory value of returned goods recorded

    /**
     * Net recorded cash movement: POS Cash + Udhari Cash + Exchange Cash - Cash Refunds Disbursed.
     * Reflects verified transaction inflows and outflows only.
     */
    private BigDecimal netRecordedCashMovement;

    /**
     * @deprecated Preserved for backward API compatibility with existing frontend callers.
     * Points to {@link #netRecordedCashMovement}. Does NOT represent physical drawer cash because
     * opening float, store cash expenses, manual cash drops, and withdrawals are not tracked.
     */
    @Deprecated
    private BigDecimal netCashInDrawer;

    private BigDecimal netUpiSettlement;
    private BigDecimal netTotalCollections;

    @Builder.Default
    private String cashDrawerTrackingStatus = "RECORDED_MOVEMENTS_ONLY";

    @Builder.Default
    private String cashDrawerNotice = "Calculated net cash represents recorded POS collections, Udhari settlements, and refund disbursements. It does not reflect physical closing drawer balance because opening cash float, store cash expenses, cash drops, and owner withdrawals are not tracked.";

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TenderCollectionSummary {
        private String paymentMethod; // CASH, UPI, etc.
        private BigDecimal posSaleAmount;
        private BigDecimal udhariSettlementAmount;
        private BigDecimal exchangeAdditionAmount;
        private BigDecimal refundDisbursedAmount;
        private BigDecimal netAmount; // Deprecated alias for netRecordedMovement
        private BigDecimal netRecordedMovement;
        private Long transactionCount;
    }
}
