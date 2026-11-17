package com.footwear.saas.modules.importexport.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.importexport.dto.ImportCommitRequestDto;
import com.footwear.saas.modules.importexport.dto.ImportDraftDto;
import com.footwear.saas.modules.importexport.dto.ImportSummaryDto;
import com.footwear.saas.modules.importexport.entity.ProductImportHistory;
import com.footwear.saas.modules.importexport.service.ExcelTemplateService;
import com.footwear.saas.modules.importexport.service.ProductImportService;
import com.footwear.saas.multitenancy.TenantContext;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/v1/import")
public class ProductImportController {

    private final ProductImportService importService;
    private final ExcelTemplateService templateService;

    public ProductImportController(ProductImportService importService, ExcelTemplateService templateService) {
        this.importService = importService;
        this.templateService = templateService;
    }

    private String requireTenant() {
        String tenantId = TenantContext.getTenantId();
        if (tenantId == null || tenantId.isBlank()) {
            throw new AccessDeniedException("Tenant context required");
        }
        return tenantId;
    }

    @GetMapping("/template")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> downloadTemplate() {
        byte[] excelBytes = templateService.generateProductImportTemplate();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"product_import_template.xlsx\"")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(excelBytes);
    }

    @PostMapping(value = "/drafts", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ImportDraftDto>> createDraft(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "imagesZip", required = false) MultipartFile imagesZip,
            @RequestParam(value = "draftName", required = false) String draftName,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        ImportDraftDto draft = importService.createDraft(tenantId, principal.getUsername(), file, imagesZip, draftName);
        return ResponseEntity.ok(ApiResponse.ok("Import draft created successfully", draft));
    }

    @GetMapping("/drafts")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<ImportDraftDto>>> getDrafts() {
        String tenantId = requireTenant();
        List<ImportDraftDto> drafts = importService.getDrafts(tenantId);
        return ResponseEntity.ok(ApiResponse.ok(drafts));
    }

    @GetMapping("/drafts/{id}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ImportDraftDto>> getDraftDetails(@PathVariable Long id) {
        String tenantId = requireTenant();
        ImportDraftDto draft = importService.getDraftDetails(tenantId, id);
        return ResponseEntity.ok(ApiResponse.ok(draft));
    }

    @PostMapping("/drafts/{id}/lock")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> acquireLock(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        importService.acquireDraftLock(tenantId, id, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.ok("Lock acquired successfully", null));
    }

    @PostMapping("/drafts/{id}/unlock")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> releaseLock(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        importService.releaseDraftLock(tenantId, id, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.ok("Lock released successfully", null));
    }

    @DeleteMapping("/drafts/{id}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteDraft(@PathVariable Long id) {
        String tenantId = requireTenant();
        importService.deleteDraft(tenantId, id);
        return ResponseEntity.ok(ApiResponse.ok("Draft deleted successfully", null));
    }

    @PostMapping("/commit")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ImportSummaryDto>> commitImport(
            @Valid @RequestBody ImportCommitRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        ImportSummaryDto summary = importService.commitImport(tenantId, principal.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.ok("Import processed successfully", summary));
    }

    @GetMapping("/history")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<ProductImportHistory>>> getImportHistory() {
        String tenantId = requireTenant();
        List<ProductImportHistory> history = importService.getImportHistories(tenantId);
        return ResponseEntity.ok(ApiResponse.ok(history));
    }
}
