package com.footwear.saas.modules.tenant.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "tenant_settings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantSettings {

    @Id
    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @Column(name = "allow_staff_discount", nullable = false)
    @Builder.Default
    private Boolean allowStaffDiscount = false;

    @Column(name = "max_discount_percentage", precision = 5, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal maxDiscountPercentage = new BigDecimal("15.00");

    @Column(name = "low_stock_alert_threshold", nullable = false)
    @Builder.Default
    private Integer lowStockAlertThreshold = 5;

    @Column(name = "enable_loyalty_points", nullable = false)
    @Builder.Default
    private Boolean enableLoyaltyPoints = true;

    @Column(name = "default_tax_rate", precision = 5, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal defaultTaxRate = new BigDecimal("0.00");

    @Column(name = "receipt_header_message", length = 255)
    private String receiptHeaderMessage;

    @Column(name = "receipt_footer_message", length = 255)
    private String receiptFooterMessage;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}

