package com.footwear.saas.modules.billing.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.billing.dto.BillCustomizationDto;
import com.footwear.saas.modules.billing.dto.LogoUploadResponse;
import com.footwear.saas.modules.billing.dto.UpdateBillCustomizationRequest;
import com.footwear.saas.modules.billing.service.BillCustomizationService;
import com.footwear.saas.modules.pos.service.InvoicePdfService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/billing/customization")
@RequiredArgsConstructor
public class BillCustomizationController {

    private final BillCustomizationService customizationService;
    private final InvoicePdfService invoicePdfService;

    @GetMapping
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<BillCustomizationDto>> getCustomization() {
        BillCustomizationDto dto = customizationService.getCustomizationForCurrentTenant();
        return ResponseEntity.ok(ApiResponse.ok("Bill customization retrieved successfully", dto));
    }

    @PutMapping
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<BillCustomizationDto>> updateCustomization(
            @Valid @RequestBody UpdateBillCustomizationRequest request,
            HttpServletRequest httpRequest
    ) {
        BillCustomizationDto updated = customizationService.updateCustomization(request, httpRequest);
        return ResponseEntity.ok(ApiResponse.ok("Bill customization updated successfully", updated));
    }

    @PostMapping("/reset")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<BillCustomizationDto>> resetToDefault(HttpServletRequest httpRequest) {
        BillCustomizationDto reset = customizationService.resetToDefault(httpRequest);
        return ResponseEntity.ok(ApiResponse.ok("Bill customization reset to default template", reset));
    }

    @PostMapping(value = "/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<LogoUploadResponse>> uploadLogo(
            @RequestParam("file") MultipartFile file,
            HttpServletRequest httpRequest
    ) {
        LogoUploadResponse response = customizationService.uploadLogo(file, httpRequest);
        return ResponseEntity.ok(ApiResponse.ok("Shop logo uploaded and saved successfully", response));
    }

    @PostMapping("/sample-pdf")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> previewSamplePdf(
            @RequestBody(required = false) UpdateBillCustomizationRequest request,
            @RequestParam(name = "lang", defaultValue = "bilingual") String lang
    ) {
        BillCustomizationDto base = customizationService.getCustomizationForCurrentTenant();
        if (request != null) {
            // Apply transient request overrides if provided
            if (request.getTemplateName() != null) base.setTemplateName(request.getTemplateName());
            if (request.getLogoUrl() != null) base.setLogoUrl(request.getLogoUrl());
            if (request.getLogoPosition() != null) base.setLogoPosition(request.getLogoPosition());
            if (request.getLogoSize() != null) base.setLogoSize(request.getLogoSize());
            if (request.getPrimaryColor() != null) base.setPrimaryColor(request.getPrimaryColor());
            if (request.getFontStyle() != null) base.setFontStyle(request.getFontStyle());
            if (request.getFontSize() != null) base.setFontSize(request.getFontSize());
            if (request.getTextAlignment() != null) base.setTextAlignment(request.getTextAlignment());
            if (request.getHeaderMessage() != null) base.setHeaderMessage(request.getHeaderMessage());
            if (request.getFooterMessage() != null) base.setFooterMessage(request.getFooterMessage());
            if (request.getThankYouMessage() != null) base.setThankYouMessage(request.getThankYouMessage());
            if (request.getReturnPolicyText() != null) base.setReturnPolicyText(request.getReturnPolicyText());
            if (request.getShowBrand() != null) base.setShowBrand(request.getShowBrand());
            if (request.getShowArticleNumber() != null) base.setShowArticleNumber(request.getShowArticleNumber());
            if (request.getShowSku() != null) base.setShowSku(request.getShowSku());
            if (request.getShowSize() != null) base.setShowSize(request.getShowSize());
            if (request.getShowColor() != null) base.setShowColor(request.getShowColor());
            if (request.getShowCustomerDetails() != null) base.setShowCustomerDetails(request.getShowCustomerDetails());
            if (request.getShowTaxBreakdown() != null) base.setShowTaxBreakdown(request.getShowTaxBreakdown());
            if (request.getShowMrp() != null) base.setShowMrp(request.getShowMrp());
            if (request.getShowDiscount() != null) base.setShowDiscount(request.getShowDiscount());
            if (request.getShowReturnPolicy() != null) base.setShowReturnPolicy(request.getShowReturnPolicy());
            if (request.getQrPosition() != null) base.setQrPosition(request.getQrPosition());
            if (request.getQrSize() != null) base.setQrSize(request.getQrSize());
            if (request.getQrCustomText() != null) base.setQrCustomText(request.getQrCustomText());
            if (request.getDefaultPaperSize() != null) base.setDefaultPaperSize(request.getDefaultPaperSize());
        }

        byte[] pdf = invoicePdfService.generateSampleInvoicePdf(base, lang);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("inline", "Sample-Invoice.pdf");
        return ResponseEntity.ok().headers(headers).body(pdf);
    }
}
