package com.footwear.saas.modules.gst.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.footwear.saas.modules.pos.entity.Sale;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "gst_invoices")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GstInvoice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_id")
    private Sale sale;

    @Column(name = "invoice_number", length = 100, nullable = false)
    private String invoiceNumber;

    @Column(name = "invoice_type", length = 30, nullable = false)
    private String invoiceType; // TAX_INVOICE, BILL_OF_SUPPLY, NON_GST_INVOICE

    @Column(name = "financial_year", length = 20, nullable = false)
    private String financialYear;

    @Column(name = "seller_gstin", length = 15)
    private String sellerGstin;

    @Column(name = "seller_legal_name", length = 200)
    private String sellerLegalName;

    @Column(name = "seller_state_code", length = 2, nullable = false)
    @Builder.Default
    private String sellerStateCode = "27";

    @Column(name = "seller_state_name", length = 100, nullable = false)
    @Builder.Default
    private String sellerStateName = "Maharashtra";

    @Column(name = "buyer_name", length = 100)
    private String buyerName;

    @Column(name = "buyer_phone", length = 50)
    private String buyerPhone;

    @Column(name = "buyer_gstin", length = 15)
    private String buyerGstin; // Null for B2C, 15 chars for B2B

    @Column(name = "place_of_supply_state_code", length = 2, nullable = false)
    @Builder.Default
    private String placeOfSupplyStateCode = "27";

    @Column(name = "place_of_supply_state_name", length = 100, nullable = false)
    @Builder.Default
    private String placeOfSupplyStateName = "Maharashtra";

    @Column(name = "supply_type", length = 20, nullable = false)
    @Builder.Default
    private String supplyType = "INTRA_STATE"; // INTRA_STATE, INTER_STATE

    @Column(name = "tax_calculation_mode", length = 20, nullable = false)
    @Builder.Default
    private String taxCalculationMode = "INCLUSIVE";

    @Column(name = "total_taxable_value", precision = 12, scale = 2, nullable = false)
    private BigDecimal totalTaxableValue;

    @Column(name = "total_cgst_amount", precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal totalCgstAmount = BigDecimal.ZERO;

    @Column(name = "total_sgst_amount", precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal totalSgstAmount = BigDecimal.ZERO;

    @Column(name = "total_igst_amount", precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal totalIgstAmount = BigDecimal.ZERO;

    @Column(name = "total_tax_amount", precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal totalTaxAmount = BigDecimal.ZERO;

    @Column(name = "round_off_amount", precision = 6, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal roundOffAmount = BigDecimal.ZERO;

    @Column(name = "grand_total", precision = 12, scale = 2, nullable = false)
    private BigDecimal grandTotal;

    @Column(name = "verification_qr_data", columnDefinition = "TEXT")
    private String verificationQrData;

    @Column(name = "upi_payment_qr_data", columnDefinition = "TEXT")
    private String upiPaymentQrData;

    @Column(name = "is_cancelled", nullable = false)
    @Builder.Default
    private Boolean isCancelled = false;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancellation_reason", length = 255)
    private String cancellationReason;

    @OneToMany(mappedBy = "gstInvoice", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JsonIgnore
    @Builder.Default
    private List<GstInvoiceItem> items = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
