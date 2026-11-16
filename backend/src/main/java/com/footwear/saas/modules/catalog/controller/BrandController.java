package com.footwear.saas.modules.catalog.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.catalog.dto.BrandDto;
import com.footwear.saas.modules.catalog.dto.CreateBrandRequest;
import com.footwear.saas.modules.catalog.dto.UpdateBrandRequest;
import com.footwear.saas.modules.catalog.service.BrandService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/catalog/brands")
public class BrandController {

    private final BrandService brandService;

    public BrandController(BrandService brandService) {
        this.brandService = brandService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<BrandDto>> createBrand(@Valid @RequestBody CreateBrandRequest request) {
        BrandDto created = brandService.createBrand(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Brand created successfully", created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<BrandDto>> updateBrand(
            @PathVariable Long id,
            @Valid @RequestBody UpdateBrandRequest request
    ) {
        BrandDto updated = brandService.updateBrand(id, request);
        return ResponseEntity.ok(ApiResponse.ok("Brand updated successfully", updated));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<BrandDto>> getBrand(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(brandService.getBrand(id)));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Page<BrandDto>>> listBrands(
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(brandService.listBrands(pageable)));
    }

    @GetMapping("/active")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<BrandDto>>> listActiveBrands() {
        return ResponseEntity.ok(ApiResponse.ok(brandService.listAllActiveBrands()));
    }

    @PatchMapping("/{id}/toggle-status")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<BrandDto>> toggleBrandStatus(@PathVariable Long id) {
        BrandDto updated = brandService.toggleBrandStatus(id);
        return ResponseEntity.ok(ApiResponse.ok("Brand status updated", updated));
    }
}

