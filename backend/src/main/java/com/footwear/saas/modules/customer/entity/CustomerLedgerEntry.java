package com.footwear.saas.modules.customer.entity;

import com.footwear.saas.modules.pos.entity.Sale;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "customer_ledger_entries")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CustomerLedgerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_id")
    private Sale sale;

    @Column(name = "entry_type", length = 20, nullable = false)
    private String entryType; // 'DEBIT' (Credit Sale), 'CREDIT' (Payment Received)

    @Column(name = "amount", precision = 12, scale = 2, nullable = false)
    private BigDecimal amount;

    @Column(name = "balance_before", precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal balanceBefore = BigDecimal.ZERO;

    @Column(name = "balance_after", precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal balanceAfter = BigDecimal.ZERO;

    @Column(name = "payment_method", length = 30)
    private String paymentMethod; // 'CASH', 'UPI', 'CREDIT_SALE'

    @Column(name = "reference_number", length = 100)
    private String referenceNumber; // Sale number or Payment receipt number

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_by", length = 100, nullable = false)
    private String createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}

