package com.footwear.saas.modules.license.entity;

import com.footwear.saas.modules.tenant.entity.Tenant;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "license_payment_transactions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LicensePaymentTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false, updatable = false)
    private String tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", referencedColumnName = "id", insertable = false, updatable = false)
    private Tenant tenant;

    @Column(name = "license_payment_request_id", updatable = false)
    private Long licensePaymentRequestId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "license_payment_request_id", insertable = false, updatable = false)
    private LicensePaymentRequest licensePaymentRequest;

    @Column(name = "amount", precision = 12, scale = 2, nullable = false, updatable = false)
    private BigDecimal amount;

    @Column(name = "currency", length = 10, nullable = false, updatable = false)
    @Builder.Default
    private String currency = "INR";

    @Column(name = "payment_method", length = 30, nullable = false, updatable = false)
    private String paymentMethod;

    @Column(name = "transaction_reference", length = 100, nullable = false, updatable = false)
    private String transactionReference;

    @Column(name = "payment_date", updatable = false)
    private java.time.LocalDate paymentDate;

    @Column(name = "verification_status", length = 30, nullable = false, updatable = false)
    @Builder.Default
    private String verificationStatus = "VERIFIED";

    @Column(name = "verified_by", length = 100, nullable = false, updatable = false)
    private String verifiedBy;

    @Column(name = "verified_at", nullable = false, updatable = false)
    @Builder.Default
    private Instant verifiedAt = Instant.now();

    @Column(name = "notes", length = 500, updatable = false)
    private String notes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}

