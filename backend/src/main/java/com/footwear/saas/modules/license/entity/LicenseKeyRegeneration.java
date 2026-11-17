package com.footwear.saas.modules.license.entity;

import com.footwear.saas.modules.tenant.entity.Tenant;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "license_key_regenerations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LicenseKeyRegeneration {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", referencedColumnName = "id", insertable = false, updatable = false)
    private Tenant tenant;

    @Column(name = "old_license_key_id", nullable = false)
    private Long oldLicenseKeyId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "old_license_key_id", insertable = false, updatable = false)
    private LicenseKey oldLicenseKey;

    @Column(name = "new_license_key_id", nullable = false)
    private Long newLicenseKeyId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "new_license_key_id", insertable = false, updatable = false)
    private LicenseKey newLicenseKey;

    @Column(name = "old_key_mask", length = 50, nullable = false)
    private String oldKeyMask;

    @Column(name = "new_key_mask", length = 50, nullable = false)
    private String newKeyMask;

    @Column(name = "reason", length = 500, nullable = false)
    private String reason;

    @Column(name = "regenerated_by", length = 100, nullable = false)
    private String regeneratedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}

