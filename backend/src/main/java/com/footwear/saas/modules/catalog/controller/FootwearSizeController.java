package com.footwear.saas.modules.catalog.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.catalog.dto.FootwearSizeDto;
import com.footwear.saas.modules.catalog.dto.FootwearSizeSystemDto;
import com.footwear.saas.modules.catalog.dto.SizeConversionDto;
import com.footwear.saas.modules.catalog.service.FootwearSizeService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/catalog/sizes")
public class FootwearSizeController {

    private final FootwearSizeService sizeService;

    public FootwearSizeController(FootwearSizeService sizeService) {
        this.sizeService = sizeService;
    }

    @GetMapping("/systems")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<FootwearSizeSystemDto>>> listSizeSystems() {
        return ResponseEntity.ok(ApiResponse.ok(sizeService.listSizeSystems()));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<FootwearSizeDto>>> listSizes(
            @RequestParam(defaultValue = "EU") String systemCode,
            @RequestParam(required = false) String gender
    ) {
        return ResponseEntity.ok(ApiResponse.ok(sizeService.listSizesForSystem(systemCode, gender)));
    }

    @GetMapping("/conversions")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<SizeConversionDto>>> getConversions(
            @RequestParam(required = false) String fromSystem,
            @RequestParam(required = false) String sizeValue
    ) {
        if (StringUtils.hasText(fromSystem) && StringUtils.hasText(sizeValue)) {
            return ResponseEntity.ok(ApiResponse.ok(sizeService.getConversionsForSize(fromSystem, sizeValue)));
        }
        return ResponseEntity.ok(ApiResponse.ok(sizeService.listAllConversions()));
    }
}

