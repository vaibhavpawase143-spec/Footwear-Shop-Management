package com.footwear.saas.modules.catalog.controller;

import com.footwear.saas.modules.purchase.service.PurchasePdfService;
import com.footwear.saas.multitenancy.TenantContext;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/catalog/labels")
public class CatalogLabelController {

    private final PurchasePdfService purchasePdfService;

    public CatalogLabelController(PurchasePdfService purchasePdfService) {
        this.purchasePdfService = purchasePdfService;
    }

    @GetMapping("/pdf")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportVariantLabelsPdf(
            @RequestParam List<Long> variantIds,
            @RequestParam(defaultValue = "1") int copies
    ) {
        byte[] bytes = purchasePdfService.generateVariantLabelsPdf(TenantContext.getTenantId(), variantIds, copies);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore().mustRevalidate())
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PDF_VALUE)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"barcode_labels.pdf\"")
                .body(bytes);
    }

    @GetMapping("/zpl")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportVariantLabelsZpl(
            @RequestParam List<Long> variantIds,
            @RequestParam(defaultValue = "1") int copies
    ) {
        byte[] bytes = purchasePdfService.generateVariantLabelsZpl(TenantContext.getTenantId(), variantIds, copies);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore().mustRevalidate())
                .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_PLAIN_VALUE)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"barcode_labels.zpl\"")
                .body(bytes);
    }
}
