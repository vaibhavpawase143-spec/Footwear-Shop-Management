package com.footwear.saas.modules.pos.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.pos.dto.*;
import com.footwear.saas.modules.pos.service.PosService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/pos")
public class PosController {

    private final PosService posService;

    public PosController(PosService posService) {
        this.posService = posService;
    }

    @PostMapping("/checkout")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<SaleDto>> checkout(
            @Valid @RequestBody CheckoutRequest request,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        Long userId = principal != null ? principal.getId() : 1L;
        String username = principal != null ? principal.getUsername() : "CASHIER";

        SaleDto saleDto = posService.checkout(request, userId, username, httpRequest);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Sale completed successfully", saleDto));
    }

    @GetMapping("/sales")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Page<SaleDto>>> searchSales(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        Page<SaleDto> page = posService.searchSales(search, startDate, endDate, pageable);
        return ResponseEntity.ok(ApiResponse.ok("Sales retrieved successfully", page));
    }

    @GetMapping("/sales/{id}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<SaleDto>> getSaleById(@PathVariable Long id) {
        SaleDto sale = posService.getSaleById(id);
        return ResponseEntity.ok(ApiResponse.ok("Sale retrieved successfully", sale));
    }

    @GetMapping("/sales/{id}/receipt")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<DigitalReceiptDto>> getReceipt(@PathVariable Long id) {
        DigitalReceiptDto receipt = posService.getReceipt(id);
        return ResponseEntity.ok(ApiResponse.ok("Receipt generated successfully", receipt));
    }

    @GetMapping("/summary/today")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<SalesDailySummaryDto>> getTodaySummary() {
        SalesDailySummaryDto summary = posService.getTodaySummary();
        return ResponseEntity.ok(ApiResponse.ok("Today's sales summary retrieved", summary));
    }

    @GetMapping("/lookup")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PosVariantDto>> lookupVariant(@RequestParam String code) {
        PosVariantDto variant = posService.findVariantByBarcodeOrSku(code);
        return ResponseEntity.ok(ApiResponse.ok("Variant found", variant));
    }

    @GetMapping("/products/search")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<PosVariantDto>>> searchVariants(
            @RequestParam(required = false) String query
    ) {
        List<PosVariantDto> variants = posService.searchVariants(query);
        return ResponseEntity.ok(ApiResponse.ok("Variants retrieved", variants));
    }
}
