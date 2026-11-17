package com.footwear.saas.modules.gst.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "shop_gst_settings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopGstSetting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false, unique = true)
    private String tenantId;

    @Column(name = "registration_type", length = 30, nullable = false)
    @Builder.Default
    private String registrationType = "UNREGISTERED"; // REGULAR, COMPOSITION, UNREGISTERED

    @Column(name = "gstin", length = 15)
    private String gstin;

    @Column(name = "legal_business_name", length = 200)
    private String legalBusinessName;

    @Column(name = "trade_name", length = 200)
    private String tradeName;

    @Column(name = "state_code", length = 2, nullable = false)
    @Builder.Default
    private String stateCode = "27";

    @Column(name = "state_name", length = 100, nullable = false)
    @Builder.Default
    private String stateName = "Maharashtra";

    @Column(name = "tax_calculation_mode", length = 20, nullable = false)
    @Builder.Default
    private String taxCalculationMode = "INCLUSIVE"; // INCLUSIVE, EXCLUSIVE

    @Column(name = "composition_tax_rate", precision = 5, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal compositionTaxRate = new BigDecimal("1.00");

    @Column(name = "effective_date", nullable = false)
    @Builder.Default
    private LocalDate effectiveDate = LocalDate.now();

    @Column(name = "gst_certificate_url", length = 500)
    private String gstCertificateUrl;

    @Column(name = "is_gst_enabled", nullable = false)
    @Builder.Default
    private Boolean isGstEnabled = false;

    @Column(name = "einvoice_applicable", nullable = false)
    @Builder.Default
    private Boolean einvoiceApplicable = false;

    @Column(name = "updated_by", length = 100)
    private String updatedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
