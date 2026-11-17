package com.footwear.saas.modules.backup.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(name = "backup_subscriptions", uniqueConstraints = {
        @UniqueConstraint(name = "uk_backup_subscriptions_tenant", columnNames = {"tenant_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BackupSubscription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @Column(name = "entitlement_status", length = 30, nullable = false)
    @Builder.Default
    private String entitlementStatus = "NOT_PURCHASED"; // NOT_PURCHASED, PAYMENT_PENDING, APPROVED, ACTIVE, EXPIRED, SUSPENDED, TRIAL

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plan_id")
    private BackupPricingPlan plan;

    @Column(name = "storage_limit_bytes", nullable = false)
    @Builder.Default
    private Long storageLimitBytes = 0L;

    @Column(name = "storage_used_bytes", nullable = false)
    @Builder.Default
    private Long storageUsedBytes = 0L;

    @Column(name = "free_restores_remaining", nullable = false)
    @Builder.Default
    private Integer freeRestoresRemaining = 0;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "last_payment_request_id")
    private Long lastPaymentRequestId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
