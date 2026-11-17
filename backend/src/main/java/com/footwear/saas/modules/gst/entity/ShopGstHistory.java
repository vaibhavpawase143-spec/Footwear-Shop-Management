package com.footwear.saas.modules.gst.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "shop_gst_history")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopGstHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @Column(name = "old_registration_type", length = 30)
    private String oldRegistrationType;

    @Column(name = "new_registration_type", length = 30, nullable = false)
    private String newRegistrationType;

    @Column(name = "old_gstin", length = 15)
    private String oldGstin;

    @Column(name = "new_gstin", length = 15)
    private String newGstin;

    @Column(name = "effective_date", nullable = false)
    private LocalDate effectiveDate;

    @Column(name = "reason", length = 255)
    private String reason;

    @Column(name = "changed_by", length = 100, nullable = false)
    private String changedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
