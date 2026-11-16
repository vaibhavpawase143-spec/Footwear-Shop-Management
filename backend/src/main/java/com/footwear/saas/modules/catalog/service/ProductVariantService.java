package com.footwear.saas.modules.catalog.service;

import com.footwear.saas.modules.catalog.dto.CreateVariantRequest;
import com.footwear.saas.modules.catalog.dto.ProductVariantDto;
import com.footwear.saas.modules.catalog.dto.UpdateVariantRequest;
import com.footwear.saas.modules.catalog.entity.FootwearSize;
import com.footwear.saas.modules.catalog.entity.FootwearSizeSystem;
import com.footwear.saas.modules.catalog.entity.Product;
import com.footwear.saas.modules.catalog.entity.ProductVariant;
import com.footwear.saas.modules.catalog.repository.FootwearSizeRepository;
import com.footwear.saas.modules.catalog.repository.FootwearSizeSystemRepository;
import com.footwear.saas.modules.catalog.repository.ProductRepository;
import com.footwear.saas.modules.catalog.repository.ProductVariantRepository;
import com.footwear.saas.multitenancy.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.List;

@Service
@Transactional
public class ProductVariantService {

    private final ProductVariantRepository variantRepository;
    private final ProductRepository productRepository;
    private final FootwearSizeSystemRepository sizeSystemRepository;
    private final FootwearSizeRepository sizeRepository;

    public ProductVariantService(
            ProductVariantRepository variantRepository,
            ProductRepository productRepository,
            FootwearSizeSystemRepository sizeSystemRepository,
            FootwearSizeRepository sizeRepository
    ) {
        this.variantRepository = variantRepository;
        this.productRepository = productRepository;
        this.sizeSystemRepository = sizeSystemRepository;
        this.sizeRepository = sizeRepository;
    }

    public ProductVariantDto addVariant(Long productId, CreateVariantRequest request) {
        String tenantId = requireTenantId();

        Product product = productRepository.findByIdAndTenantId(productId, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found or does not belong to this shop: " + productId));

        // Validate price consistency
        validatePrices(request.getSellingPrice(), request.getMrp());

        // Validate unique size and color combination for this product
        if (variantRepository.existsByTenantIdAndProductIdAndSizeValueIgnoreCaseAndColorIgnoreCase(
                tenantId, productId, request.getSizeValue().trim(), request.getColor().trim())) {
            throw new IllegalArgumentException("A variant with size '" + request.getSizeValue() + "' and color '" + request.getColor() + "' already exists for this product.");
        }

        // Validate SKU uniqueness within the tenant
        String sku = request.getSku().trim().toUpperCase();
        if (variantRepository.existsByTenantIdAndSkuIgnoreCase(tenantId, sku)) {
            throw new IllegalArgumentException("SKU '" + sku + "' already exists in this shop.");
        }

        // Validate Barcode uniqueness within the tenant if provided
        String barcode = null;
        if (StringUtils.hasText(request.getBarcode())) {
            barcode = request.getBarcode().trim();
            if (variantRepository.existsByTenantIdAndBarcodeIgnoreCase(tenantId, barcode)) {
                throw new IllegalArgumentException("Barcode '" + barcode + "' is already assigned to another variant in this shop.");
            }
        }

        FootwearSizeSystem sizeSystem = sizeSystemRepository.findById(request.getSizeSystemId())
                .orElseThrow(() -> new IllegalArgumentException("Footwear size system not found: " + request.getSizeSystemId()));

        FootwearSize size = null;
        if (request.getSizeId() != null) {
            size = sizeRepository.findById(request.getSizeId()).orElse(null);
        }

        ProductVariant variant = ProductVariant.builder()
                .tenantId(tenantId)
                .product(product)
                .sizeSystem(sizeSystem)
                .size(size)
                .sizeValue(request.getSizeValue().trim())
                .color(request.getColor().trim())
                .sku(sku)
                .barcode(barcode)
                .sellingPrice(request.getSellingPrice())
                .mrp(request.getMrp())
                .status(StringUtils.hasText(request.getStatus()) ? request.getStatus().trim().toUpperCase() : "ACTIVE")
                .build();

        return mapToDto(variantRepository.save(variant));
    }

    public ProductVariantDto updateVariant(Long variantId, UpdateVariantRequest request) {
        String tenantId = requireTenantId();

        ProductVariant variant = variantRepository.findByIdAndTenantId(variantId, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Product variant not found: " + variantId));

        BigDecimal sellingPrice = request.getSellingPrice() != null ? request.getSellingPrice() : variant.getSellingPrice();
        BigDecimal mrp = request.getMrp() != null ? request.getMrp() : variant.getMrp();
        validatePrices(sellingPrice, mrp);
        variant.setSellingPrice(sellingPrice);
        variant.setMrp(mrp);

        String newSizeValue = StringUtils.hasText(request.getSizeValue()) ? request.getSizeValue().trim() : variant.getSizeValue();
        String newColor = StringUtils.hasText(request.getColor()) ? request.getColor().trim() : variant.getColor();

        if (!newSizeValue.equalsIgnoreCase(variant.getSizeValue()) || !newColor.equalsIgnoreCase(variant.getColor())) {
            if (variantRepository.existsByTenantIdAndProductIdAndSizeValueIgnoreCaseAndColorIgnoreCaseAndIdNot(
                    tenantId, variant.getProduct().getId(), newSizeValue, newColor, variantId)) {
                throw new IllegalArgumentException("Another variant with size '" + newSizeValue + "' and color '" + newColor + "' already exists for this product.");
            }
            variant.setSizeValue(newSizeValue);
            variant.setColor(newColor);
        }

        if (StringUtils.hasText(request.getSku())) {
            String newSku = request.getSku().trim().toUpperCase();
            if (!newSku.equalsIgnoreCase(variant.getSku())) {
                if (variantRepository.existsByTenantIdAndSkuIgnoreCaseAndIdNot(tenantId, newSku, variantId)) {
                    throw new IllegalArgumentException("SKU '" + newSku + "' already exists in this shop.");
                }
                variant.setSku(newSku);
            }
        }

        if (request.getBarcode() != null) {
            String newBarcode = StringUtils.hasText(request.getBarcode()) ? request.getBarcode().trim() : null;
            if (newBarcode != null && !newBarcode.equalsIgnoreCase(variant.getBarcode())) {
                if (variantRepository.existsByTenantIdAndBarcodeIgnoreCaseAndIdNot(tenantId, newBarcode, variantId)) {
                    throw new IllegalArgumentException("Barcode '" + newBarcode + "' is already assigned to another variant in this shop.");
                }
            }
            variant.setBarcode(newBarcode);
        }

        if (request.getSizeSystemId() != null && !request.getSizeSystemId().equals(variant.getSizeSystem().getId())) {
            FootwearSizeSystem sizeSystem = sizeSystemRepository.findById(request.getSizeSystemId())
                    .orElseThrow(() -> new IllegalArgumentException("Size system not found: " + request.getSizeSystemId()));
            variant.setSizeSystem(sizeSystem);
        }

        if (request.getSizeId() != null) {
            FootwearSize size = sizeRepository.findById(request.getSizeId()).orElse(null);
            variant.setSize(size);
        }

        if (StringUtils.hasText(request.getStatus())) {
            variant.setStatus(request.getStatus().trim().toUpperCase());
        }

        return mapToDto(variantRepository.save(variant));
    }

    @Transactional(readOnly = true)
    public ProductVariantDto getVariant(Long id) {
        String tenantId = requireTenantId();
        ProductVariant variant = variantRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Variant not found: " + id));
        return mapToDto(variant);
    }

    @Transactional(readOnly = true)
    public List<ProductVariantDto> listVariantsForProduct(Long productId) {
        String tenantId = requireTenantId();
        return variantRepository.findAllByProductIdAndTenantId(productId, tenantId).stream()
                .map(this::mapToDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductVariantDto lookupByBarcode(String barcode) {
        String tenantId = requireTenantId();
        if (!StringUtils.hasText(barcode)) {
            throw new IllegalArgumentException("Barcode is required for lookup");
        }
        return variantRepository.findByTenantIdAndBarcodeIgnoreCase(tenantId, barcode.trim())
                .map(this::mapToDto)
                .orElseThrow(() -> new IllegalArgumentException("No variant found with barcode '" + barcode + "' in this shop."));
    }

    @Transactional(readOnly = true)
    public ProductVariantDto lookupBySku(String sku) {
        String tenantId = requireTenantId();
        if (!StringUtils.hasText(sku)) {
            throw new IllegalArgumentException("SKU is required for lookup");
        }
        return variantRepository.findByTenantIdAndSkuIgnoreCase(tenantId, sku.trim())
                .map(this::mapToDto)
                .orElseThrow(() -> new IllegalArgumentException("No variant found with SKU '" + sku + "' in this shop."));
    }

    public void deleteVariant(Long id) {
        String tenantId = requireTenantId();
        ProductVariant variant = variantRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Variant not found: " + id));
        variantRepository.delete(variant);
    }

    private void validatePrices(BigDecimal sellingPrice, BigDecimal mrp) {
        if (sellingPrice == null || mrp == null) {
            throw new IllegalArgumentException("Selling price and MRP must not be null");
        }
        if (sellingPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Selling price must not be negative");
        }
        if (mrp.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("MRP must not be negative");
        }
        if (mrp.compareTo(sellingPrice) < 0) {
            throw new IllegalArgumentException("MRP (" + mrp + ") cannot be less than selling price (" + sellingPrice + ")");
        }
    }

    private String requireTenantId() {
        String tenantId = TenantContext.getTenantId();
        if (!StringUtils.hasText(tenantId)) {
            throw new IllegalStateException("Tenant context is required for variant operations");
        }
        return tenantId;
    }

    public ProductVariantDto mapToDto(ProductVariant variant) {
        return ProductVariantDto.builder()
                .id(variant.getId())
                .productId(variant.getProduct().getId())
                .productName(variant.getProduct().getName())
                .articleNumber(variant.getProduct().getArticleNumber())
                .brandName(variant.getProduct().getBrand() != null ? variant.getProduct().getBrand().getName() : null)
                .sizeSystemId(variant.getSizeSystem().getId())
                .sizeSystemCode(variant.getSizeSystem().getCode())
                .sizeId(variant.getSize() != null ? variant.getSize().getId() : null)
                .sizeValue(variant.getSizeValue())
                .color(variant.getColor())
                .sku(variant.getSku())
                .barcode(variant.getBarcode())
                .sellingPrice(variant.getSellingPrice())
                .mrp(variant.getMrp())
                .status(variant.getStatus())
                .createdAt(variant.getCreatedAt())
                .updatedAt(variant.getUpdatedAt())
                .build();
    }
}

