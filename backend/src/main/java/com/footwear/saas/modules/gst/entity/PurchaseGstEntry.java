package com.footwear.saas.modules.gst.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "purchase_gst_entries")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PurchaseGstEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @Column(name = "purchase_number", length = 100, nullable = false)
    private String purchaseNumber;

    @Column(name = "supplier_name", length = 200, nullable = false)
    private String supplierName;

    @Column(name = "supplier_gstin", length = 15, nullable = false)
    private String supplierGstin;

    @Column(name = "supplier_state_code", length = 2, nullable = false)
    @Builder.Default
    private String supplierStateCode = "27";

    @Column(name = "supplier_invoice_number", length = 100, nullable = false)
    private String supplierInvoiceNumber;

    @Column(name = "supplier_invoice_date", nullable = false)
    private LocalDate supplierInvoiceDate;

    @Column(name = "place_of_supply_state_code", length = 2, nullable = false)
    @Builder.Default
    private String placeOfSupplyStateCode = "27";

    @Column(name = "supply_type", length = 20, nullable = false)
    @Builder.Default
    private String supplyType = "INTRA_STATE";

    @Column(name = "total_taxable_value", precision = 12, scale = 2, nullable = false)
    private BigDecimal totalTaxableValue;

    @Column(name = "total_cgst", precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal totalCgst = BigDecimal.ZERO;

    @Column(name = "total_sgst", precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal totalSgst = BigDecimal.ZERO;

    @Column(name = "total_igst", precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal totalIgst = BigDecimal.ZERO;

    @Column(name = "total_invoice_amount", precision = 12, scale = 2, nullable = false)
    private BigDecimal totalInvoiceAmount;

    @Column(name = "itc_eligibility", length = 50, nullable = false)
    @Builder.Default
    private String itcEligibility = "ELIGIBLE"; // ELIGIBLE, INELIGIBLE_COMPOSITION_UNREGISTERED, BLOCKED_SEC_17_5

    @Column(name = "eligible_cgst", precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal eligibleCgst = BigDecimal.ZERO;

    @Column(name = "eligible_sgst", precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal eligibleSgst = BigDecimal.ZERO;

    @Column(name = "eligible_igst", precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal eligibleIgst = BigDecimal.ZERO;

    @Column(name = "uploaded_invoice_document_url", length = 500)
    private String uploadedInvoiceDocumentUrl;

    @Column(name = "ocr_extracted_json", columnDefinition = "TEXT")
    private String ocrExtractedJson;

    @Column(name = "is_verified_by_owner", nullable = false)
    @Builder.Default
    private Boolean isVerifiedByOwner = false;

    @Column(name = "verified_by", length = 100)
    private String verifiedBy;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "status", length = 30, nullable = false)
    @Builder.Default
    private String status = "CONFIRMED"; // DRAFT_OCR, CONFIRMED, REJECTED, CANCELLED

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @OneToMany(mappedBy = "purchaseEntry", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JsonIgnore
    @Builder.Default
    private List<PurchaseGstItem> items = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
