package com.footwear.saas.modules.license.entity;

import com.footwear.saas.modules.tenant.entity.Tenant;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(name = "tenant_licenses")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantLicense {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false, unique = true)
    private String tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", referencedColumnName = "id", insertable = false, updatable = false)
    private Tenant tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "license_plan_id", nullable = false)
    private LicensePlan licensePlan;

    @Enumerated(EnumType.STRING)
    @Column(name = "license_status", length = 30, nullable = false)
    @Builder.Default
    private LicenseStatus licenseStatus = LicenseStatus.TRIAL_ACTIVE;

    @Column(name = "trial_started_at")
    private Instant trialStartedAt;

    @Column(name = "trial_expires_at")
    private Instant trialExpiresAt;

    @Column(name = "paid_activated_at")
    private Instant paidActivatedAt;

    @Column(name = "paid_expires_at")
    private Instant paidExpiresAt;

    @Column(name = "grace_period_ends_at")
    private Instant gracePeriodEndsAt;

    @Column(name = "activated_by", length = 100)
    private String activatedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}

