package com.footwear.saas.modules.license.entity;

import com.footwear.saas.modules.tenant.entity.Tenant;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(name = "license_keys")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LicenseKey {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_license_id")
    private Long tenantLicenseId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_license_id", insertable = false, updatable = false)
    private TenantLicense tenantLicense;

    @Column(name = "tenant_id", length = 64)
    private String tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", referencedColumnName = "id", insertable = false, updatable = false)
    private Tenant tenant;

    @Column(name = "payment_request_id")
    private Long paymentRequestId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_request_id", insertable = false, updatable = false)
    private LicensePaymentRequest paymentRequest;

    @Column(name = "key_hash", length = 128, nullable = false, unique = true)
    private String keyHash;

    @Column(name = "key_prefix", length = 20, nullable = false)
    private String keyPrefix;

    @Column(name = "key_mask", length = 50)
    private String keyMask;

    @Column(name = "idempotency_key", length = 100)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "key_status", length = 30, nullable = false)
    @Builder.Default
    private LicenseKeyStatus keyStatus = LicenseKeyStatus.GENERATED;

    @Column(name = "generated_by", length = 100, nullable = false)
    private String generatedBy;

    @Column(name = "assigned_at")
    private Instant assignedAt;

    @Column(name = "activated_at")
    private Instant activatedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
