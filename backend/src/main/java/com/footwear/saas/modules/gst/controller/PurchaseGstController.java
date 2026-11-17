package com.footwear.saas.modules.gst.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.gst.dto.CreatePurchaseGstRequestDto;
import com.footwear.saas.modules.gst.dto.OcrExtractionResultDto;
import com.footwear.saas.modules.gst.dto.PurchaseGstEntryDto;
import com.footwear.saas.modules.gst.service.PurchaseGstService;
import com.footwear.saas.modules.gst.service.PurchaseOcrService;
import com.footwear.saas.multitenancy.TenantContext;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/gst/purchases")
@RequiredArgsConstructor
public class PurchaseGstController {

    private final PurchaseGstService purchaseService;
    private final PurchaseOcrService ocrService;

    @PostMapping
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PurchaseGstEntryDto>> createPurchase(
            @Valid @RequestBody CreatePurchaseGstRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        String performedBy = resolveUsername(principal);
        PurchaseGstEntryDto created = purchaseService.createPurchaseEntry(tenantId, request, performedBy);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Purchase GST entry recorded successfully", created));
    }

    @PostMapping("/ocr-parse")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<OcrExtractionResultDto>> parseOcr(
            @RequestBody Map<String, String> body
    ) {
        String rawText = body.get("rawText");
        OcrExtractionResultDto result = ocrService.parseInvoiceText(rawText);
        return ResponseEntity.ok(ApiResponse.ok("OCR extraction completed", result));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<PurchaseGstEntryDto>>> getPurchases(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        List<PurchaseGstEntryDto> list = purchaseService.getPurchases(tenantId, startDate, endDate);
        return ResponseEntity.ok(ApiResponse.ok("Purchase GST entries retrieved successfully", list));
    }

    @GetMapping("/{entryId}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PurchaseGstEntryDto>> getPurchaseById(
            @PathVariable Long entryId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        return purchaseService.getPurchaseById(tenantId, entryId)
                .map(entry -> ResponseEntity.ok(ApiResponse.ok("Purchase entry found", entry)))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error("Purchase entry not found")));
    }

    @PostMapping("/{entryId}/verify")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PurchaseGstEntryDto>> verifyPurchase(
            @PathVariable Long entryId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        String performedBy = resolveUsername(principal);
        PurchaseGstEntryDto verified = purchaseService.verifyPurchase(tenantId, entryId, performedBy);
        return ResponseEntity.ok(ApiResponse.ok("Purchase GST entry verified by owner", verified));
    }

    private String resolveTenantId(UserPrincipal principal) {
        if (principal != null && principal.getTenantId() != null) {
            return principal.getTenantId();
        }
        String ctx = TenantContext.getTenantId();
        if (ctx != null && !ctx.isBlank()) {
            return ctx;
        }
        throw new IllegalStateException("Tenant ID not found in security context");
    }

    private String resolveUsername(UserPrincipal principal) {
        if (principal != null && principal.getUsername() != null) {
            return principal.getUsername();
        }
        return "SYSTEM";
    }
}
