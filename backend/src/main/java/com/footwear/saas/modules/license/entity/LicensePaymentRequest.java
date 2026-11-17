package com.footwear.saas.modules.license.entity;

import com.footwear.saas.modules.tenant.entity.Tenant;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "license_payment_requests")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LicensePaymentRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", referencedColumnName = "id", insertable = false, updatable = false)
    private Tenant tenant;

    @Column(name = "tenant_license_id", nullable = false)
    private Long tenantLicenseId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_license_id", insertable = false, updatable = false)
    private TenantLicense tenantLicense;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requested_plan_id", nullable = false)
    private LicensePlan requestedPlan;

    @Column(name = "amount", precision = 12, scale = 2, nullable = false)
    private BigDecimal amount;

    @Column(name = "plan_price_snapshot", precision = 12, scale = 2, nullable = false, updatable = false)
    private BigDecimal planPriceSnapshot;

    @Column(name = "currency", length = 10, nullable = false)
    @Builder.Default
    private String currency = "INR";

    @Column(name = "payment_method", length = 30, nullable = false)
    @Builder.Default
    private String paymentMethod = "UPI";

    @Column(name = "payment_app", length = 50)
    @Builder.Default
    private String paymentApp = "GOOGLE_PAY";

    @Column(name = "payment_date")
    private LocalDate paymentDate;

    @Column(name = "screenshot_path", length = 500)
    private String screenshotPath;

    @Column(name = "remarks", length = 500)
    private String remarks;

    @Column(name = "transaction_reference", length = 100, nullable = false)
    private String transactionReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_request_status", length = 30, nullable = false)
    @Builder.Default
    private PaymentRequestStatus paymentRequestStatus = PaymentRequestStatus.PENDING;

    @CreationTimestamp
    @Column(name = "submitted_at", nullable = false, updatable = false)
    private Instant submittedAt;

    @Column(name = "reviewed_by", length = 100)
    private String reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "verified_amount", precision = 12, scale = 2)
    private BigDecimal verifiedAmount;

    @Column(name = "verified_transaction_reference", length = 100)
    private String verifiedTransactionReference;

    @Column(name = "verification_notes", length = 500)
    private String verificationNotes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}

