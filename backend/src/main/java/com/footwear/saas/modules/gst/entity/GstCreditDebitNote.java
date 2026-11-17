package com.footwear.saas.modules.gst.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.footwear.saas.modules.returns.entity.ProductReturn;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "gst_credit_debit_notes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GstCreditDebitNote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @Column(name = "note_number", length = 100, nullable = false)
    private String noteNumber;

    @Column(name = "note_type", length = 20, nullable = false)
    private String noteType; // CREDIT_NOTE, DEBIT_NOTE

    @Column(name = "financial_year", length = 20, nullable = false)
    private String financialYear;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "original_gst_invoice_id", nullable = false)
    private GstInvoice originalGstInvoice;

    @Column(name = "original_invoice_number", length = 100, nullable = false)
    private String originalInvoiceNumber;

    @Column(name = "original_invoice_date", nullable = false)
    private Instant originalInvoiceDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "return_id")
    private ProductReturn productReturn;

    @Column(name = "reason", length = 100, nullable = false)
    private String reason; // SALES_RETURN, POST_SALE_DISCOUNT, DEFICIENCY_IN_SERVICE, CORRECTION_IN_INVOICE, OTHER

    @Column(name = "buyer_name", length = 100)
    private String buyerName;

    @Column(name = "buyer_gstin", length = 15)
    private String buyerGstin;

    @Column(name = "place_of_supply_state_code", length = 2, nullable = false)
    @Builder.Default
    private String placeOfSupplyStateCode = "27";

    @Column(name = "supply_type", length = 20, nullable = false)
    @Builder.Default
    private String supplyType = "INTRA_STATE";

    @Column(name = "total_taxable_value", precision = 12, scale = 2, nullable = false)
    private BigDecimal totalTaxableValue;

    @Column(name = "cgst_adjustment", precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal cgstAdjustment = BigDecimal.ZERO;

    @Column(name = "sgst_adjustment", precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal sgstAdjustment = BigDecimal.ZERO;

    @Column(name = "igst_adjustment", precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal igstAdjustment = BigDecimal.ZERO;

    @Column(name = "total_adjustment_amount", precision = 12, scale = 2, nullable = false)
    private BigDecimal totalAdjustmentAmount;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "issued_by", length = 100, nullable = false)
    private String issuedBy;

    @OneToMany(mappedBy = "note", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JsonIgnore
    @Builder.Default
    private List<GstCreditDebitNoteItem> items = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
