package com.footwear.saas.modules.returns.entity;

import com.footwear.saas.modules.catalog.entity.ProductVariant;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "exchange_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExchangeItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "return_id", nullable = false)
    private ProductReturn productReturn;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "replacement_variant_id", nullable = false)
    private ProductVariant replacementVariant;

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

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    @Column(name = "unit_price", precision = 12, scale = 2, nullable = false)
    private BigDecimal unitPrice;

    @Column(name = "total_price", precision = 12, scale = 2, nullable = false)
    private BigDecimal totalPrice;
}

