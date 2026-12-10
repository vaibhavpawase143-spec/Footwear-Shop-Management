package com.footwear.saas.modules.pos.entity;

import com.footwear.saas.modules.catalog.entity.ProductVariant;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "sale_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SaleItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_id", nullable = false)
    private Sale sale;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "variant_id", nullable = false)
    private ProductVariant variant;

    @Column(name = "product_name", length = 200, nullable = false)
    private String productName;

    @Column(name = "article_number", length = 100, nullable = false)
    private String articleNumber;

    @Column(name = "brand_name", length = 100)
    private String brandName;

    @Column(name = "size_system", length = 20, nullable = false)
    private String sizeSystem;

    @Column(name = "size_value", length = 20, nullable = false)
    private String sizeValue;

    @Column(name = "color", length = 50, nullable = false)
    private String color;

    @Column(name = "sku", length = 100, nullable = false)
    private String sku;

    @Column(name = "barcode", length = 100)
    private String barcode;

    @Column(name = "unit_price", precision = 12, scale = 2, nullable = false)
    private BigDecimal unitPrice;

    @Column(name = "mrp", precision = 12, scale = 2, nullable = false)
    private BigDecimal mrp;

    @Column(name = "unit_cost_snapshot", precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal unitCostSnapshot = BigDecimal.ZERO;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    @Column(name = "discount_amount", precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Column(name = "item_total", precision = 12, scale = 2, nullable = false)
    private BigDecimal itemTotal;
}

