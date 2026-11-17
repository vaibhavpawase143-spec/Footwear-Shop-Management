package com.footwear.saas.modules.gst.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.gst.dto.CancelGstInvoiceRequestDto;
import com.footwear.saas.modules.gst.dto.CreateGstInvoiceRequestDto;
import com.footwear.saas.modules.gst.dto.GstCalculationItemRequestDto;
import com.footwear.saas.modules.gst.dto.GstCalculationResultDto;
import com.footwear.saas.modules.gst.dto.GstInvoiceDto;
import com.footwear.saas.modules.gst.service.GstCalculationService;
import com.footwear.saas.modules.gst.service.GstInvoiceService;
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
import java.time.ZoneOffset;
import java.util.List;

@RestController
@RequestMapping("/api/v1/gst/invoices")
@RequiredArgsConstructor
public class GstInvoiceController {

    private final GstInvoiceService invoiceService;
    private final GstCalculationService calculationService;

    @PostMapping("/calculate")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<GstCalculationResultDto>> calculateInvoiceGst(
            @RequestParam(required = false) String buyerStateCode,
            @RequestBody List<GstCalculationItemRequestDto> items,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        GstCalculationResultDto result = calculationService.calculateInvoiceGst(tenantId, buyerStateCode, items);
        return ResponseEntity.ok(ApiResponse.ok("GST calculation preview completed", result));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<GstInvoiceDto>> createInvoice(
            @Valid @RequestBody CreateGstInvoiceRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        String performedBy = resolveUsername(principal);
        GstInvoiceDto created = invoiceService.createInvoice(tenantId, request, performedBy);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("GST Invoice generated successfully", created));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<GstInvoiceDto>>> getInvoices(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        List<GstInvoiceDto> list = invoiceService.getInvoices(
                tenantId,
                startDate != null ? startDate.atStartOfDay().toInstant(ZoneOffset.UTC) : null,
                endDate != null ? endDate.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC) : null
        );
        return ResponseEntity.ok(ApiResponse.ok("GST Invoices retrieved successfully", list));
    }

    @GetMapping("/{invoiceId}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<GstInvoiceDto>> getInvoiceById(
            @PathVariable Long invoiceId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        return invoiceService.getInvoiceById(tenantId, invoiceId)
                .map(inv -> ResponseEntity.ok(ApiResponse.ok("Invoice found", inv)))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error("Invoice not found")));
    }

    @PostMapping("/{invoiceId}/cancel")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<GstInvoiceDto>> cancelInvoice(
            @PathVariable Long invoiceId,
            @Valid @RequestBody CancelGstInvoiceRequestDto cancelReq,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        String performedBy = resolveUsername(principal);
        GstInvoiceDto cancelled = invoiceService.cancelInvoice(tenantId, invoiceId, cancelReq, performedBy);
        return ResponseEntity.ok(ApiResponse.ok("GST Invoice cancelled successfully", cancelled));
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
