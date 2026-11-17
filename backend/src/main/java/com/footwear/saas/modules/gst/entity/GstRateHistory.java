package com.footwear.saas.modules.gst.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "gst_rate_history")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GstRateHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @Column(name = "entity_type", length = 30, nullable = false)
    private String entityType; // CATEGORY, PRODUCT, SHOP_SETTING

    @Column(name = "entity_id")
    private Long entityId;

    @Column(name = "old_hsn_code", length = 20)
    private String oldHsnCode;

    @Column(name = "new_hsn_code", length = 20)
    private String newHsnCode;

    @Column(name = "old_rate", precision = 5, scale = 2)
    private BigDecimal oldRate;

    @Column(name = "new_rate", precision = 5, scale = 2)
    private BigDecimal newRate;

    @Column(name = "changed_by", length = 100, nullable = false)
    private String changedBy;

    @Column(name = "effective_from", nullable = false)
    @Builder.Default
    private Instant effectiveFrom = Instant.now();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
