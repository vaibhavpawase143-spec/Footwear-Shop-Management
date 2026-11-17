package com.footwear.saas.modules.backup.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "backup_pricing_plans")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BackupPricingPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "plan_code", length = 50, nullable = false, unique = true)
    private String planCode;

    @Column(name = "plan_name", length = 100, nullable = false)
    private String planName;

    @Column(name = "price_inr", precision = 12, scale = 2, nullable = false)
    private BigDecimal priceInr;

    @Column(name = "billing_cycle", length = 20, nullable = false)
    private String billingCycle; // ONE_TIME, MONTHLY, YEARLY

    @Column(name = "storage_limit_bytes", nullable = false)
    private Long storageLimitBytes;

    @Column(name = "free_restores_count", nullable = false)
    @Builder.Default
    private Integer freeRestoresCount = 1;

    @Column(name = "extra_restore_price_inr", precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal extraRestorePriceInr = BigDecimal.ZERO;

    @Column(name = "retention_days", nullable = false)
    @Builder.Default
    private Integer retentionDays = 30;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
