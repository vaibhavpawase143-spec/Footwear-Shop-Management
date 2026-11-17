package com.footwear.saas.modules.gst.entity;

import com.footwear.saas.modules.catalog.entity.Product;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "gst_product_settings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GstProductSetting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "hsn_code_override", length = 20)
    private String hsnCodeOverride;

    @Column(name = "gst_rate_override", precision = 5, scale = 2)
    private BigDecimal gstRateOverride;

    @Column(name = "tax_mode_override", length = 20)
    @Builder.Default
    private String taxModeOverride = "INHERIT_SHOP"; // INHERIT_SHOP, INCLUSIVE, EXCLUSIVE

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
