package com.footwear.saas.modules.gst.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(name = "gst_invoice_sequences")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GstInvoiceSequence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @Column(name = "invoice_type", length = 30, nullable = false)
    private String invoiceType; // TAX_INVOICE, BILL_OF_SUPPLY, NON_GST_INVOICE

    @Column(name = "financial_year", length = 20, nullable = false)
    private String financialYear; // e.g. 2026-27

    @Column(name = "last_number", nullable = false)
    @Builder.Default
    private Long lastNumber = 0L;

    @Column(name = "prefix", length = 20, nullable = false)
    private String prefix; // TAX, BOS, NGI

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
