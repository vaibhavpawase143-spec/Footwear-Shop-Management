package com.footwear.saas.modules.reports.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerAgingDto {
    private Long customerId;
    private String customerName;
    private String customerPhone;
    private BigDecimal creditLimit;
    private BigDecimal totalOutstanding;

    // FIFO aging buckets
    private BigDecimal current0To30;
    private BigDecimal days31To60;
    private BigDecimal days61To90;
    private BigDecimal daysOver90;

    @Builder.Default
    private BigDecimal unallocatedBalance = BigDecimal.ZERO;

    @Builder.Default
    private BigDecimal unappliedAdvance = BigDecimal.ZERO;

    @Builder.Default
    private BigDecimal reconciliationDiscrepancy = BigDecimal.ZERO;

    private Instant oldestUnpaidDate;
    private Instant lastPaymentDate;
}
