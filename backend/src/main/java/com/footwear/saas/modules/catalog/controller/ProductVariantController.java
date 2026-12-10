package com.footwear.saas.modules.catalog.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.catalog.dto.CreateVariantRequest;
import com.footwear.saas.modules.catalog.dto.ProductVariantDto;
import com.footwear.saas.modules.catalog.dto.UpdateVariantRequest;
import com.footwear.saas.modules.catalog.service.ProductVariantService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/catalog/variants")
public class ProductVariantController {

    private final ProductVariantService variantService;

    public ProductVariantController(ProductVariantService variantService) {
        this.variantService = variantService;
    }

    @PostMapping("/products/{productId}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ProductVariantDto>> addVariant(
            @PathVariable Long productId,
            @Valid @RequestBody CreateVariantRequest request
    ) {
        ProductVariantDto created = variantService.addVariant(productId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Product variant added successfully", created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ProductVariantDto>> updateVariant(
            @PathVariable Long id,
            @Valid @RequestBody UpdateVariantRequest request
    ) {
        ProductVariantDto updated = variantService.updateVariant(id, request);
        return ResponseEntity.ok(ApiResponse.ok("Product variant updated successfully", updated));
    }

    @PostMapping("/{id}/archive")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ProductVariantDto>> archiveVariant(@PathVariable Long id) {
        ProductVariantDto archived = variantService.archiveVariant(id);
        return ResponseEntity.ok(ApiResponse.ok("Variant archived successfully", archived));
    }

    @PostMapping("/{id}/reactivate")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ProductVariantDto>> reactivateVariant(@PathVariable Long id) {
        ProductVariantDto reactivated = variantService.reactivateVariant(id);
        return ResponseEntity.ok(ApiResponse.ok("Variant reactivated successfully", reactivated));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ProductVariantDto>> getVariant(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(variantService.getVariant(id)));
    }

    @GetMapping("/products/{productId}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<ProductVariantDto>>> listVariantsForProduct(
            @PathVariable Long productId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(variantService.listVariantsForProduct(productId)));
    }

    @GetMapping("/lookup")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ProductVariantDto>> lookupVariant(
            @RequestParam(required = false) String barcode,
            @RequestParam(required = false) String sku
    ) {
        if (barcode != null && !barcode.isBlank()) {
            return ResponseEntity.ok(ApiResponse.ok(variantService.lookupByBarcode(barcode)));
        } else if (sku != null && !sku.isBlank()) {
            return ResponseEntity.ok(ApiResponse.ok(variantService.lookupBySku(sku)));
        } else {
            throw new IllegalArgumentException("Either barcode or sku parameter must be provided for lookup");
        }
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteVariant(@PathVariable Long id) {
        variantService.deleteVariant(id);
        return ResponseEntity.ok(ApiResponse.ok("Variant deleted successfully", null));
    }
}

