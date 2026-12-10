package com.footwear.saas.modules.purchase.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.*;
import com.footwear.saas.modules.purchase.service.GrnService;
import com.footwear.saas.modules.purchase.service.PurchaseOrderService;
import com.footwear.saas.modules.purchase.service.PurchasePdfService;
import com.footwear.saas.modules.purchase.service.PurchaseReturnService;
import com.footwear.saas.modules.purchase.service.SupplierPaymentService;
import com.footwear.saas.modules.purchase.service.SupplierService;
import com.footwear.saas.multitenancy.TenantContext;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/purchases")
public class PurchaseController {

    private final SupplierService supplierService;
    private final PurchaseOrderService purchaseOrderService;
    private final GrnService grnService;
    private final PurchasePdfService purchasePdfService;
    private final SupplierPaymentService supplierPaymentService;
    private final PurchaseReturnService purchaseReturnService;

    public PurchaseController(
            SupplierService supplierService,
            PurchaseOrderService purchaseOrderService,
            GrnService grnService,
            PurchasePdfService purchasePdfService,
            SupplierPaymentService supplierPaymentService,
            PurchaseReturnService purchaseReturnService
    ) {
        this.supplierService = supplierService;
        this.purchaseOrderService = purchaseOrderService;
        this.grnService = grnService;
        this.purchasePdfService = purchasePdfService;
        this.supplierPaymentService = supplierPaymentService;
        this.purchaseReturnService = purchaseReturnService;
    }

    // --- Suppliers ---

    @GetMapping("/suppliers")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ApiResponse<List<SupplierDto>> listSuppliers() {
        return ApiResponse.ok(supplierService.listSuppliers(TenantContext.getTenantId()));
    }

    @PostMapping("/suppliers")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<SupplierDto>> createSupplier(@Valid @RequestBody SaveSupplierRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Supplier created", supplierService.createSupplier(TenantContext.getTenantId(), request)));
    }

    @PutMapping("/suppliers/{id}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ApiResponse<SupplierDto> updateSupplier(@PathVariable Long id, @Valid @RequestBody SaveSupplierRequest request) {
        return ApiResponse.ok("Supplier updated", supplierService.updateSupplier(TenantContext.getTenantId(), id, request));
    }

    @DeleteMapping("/suppliers/{id}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ApiResponse<Void> deactivateSupplier(@PathVariable Long id) {
        supplierService.deactivateSupplier(TenantContext.getTenantId(), id);
        return ApiResponse.ok("Supplier deactivated", null);
    }

    // --- Purchase Orders ---

    @GetMapping("/orders")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ApiResponse<List<PurchaseOrderDto>> listOrders(
            @RequestParam(required = false) Long locationId,
            @RequestParam(required = false) String status
    ) {
        return ApiResponse.ok(purchaseOrderService.listOrders(TenantContext.getTenantId(), locationId, status));
    }

    @PostMapping("/orders")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PurchaseOrderDto>> createOrder(
            @Valid @RequestBody CreatePurchaseOrderRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String username = principal != null ? principal.getUsername() : "SYSTEM";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Purchase order created", purchaseOrderService.createOrder(TenantContext.getTenantId(), username, request)));
    }

    @PostMapping("/orders/{id}/submit")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ApiResponse<PurchaseOrderDto> submitOrder(@PathVariable Long id) {
        return ApiResponse.ok("Purchase order submitted", purchaseOrderService.submitOrder(TenantContext.getTenantId(), id));
    }

    @PostMapping("/orders/{id}/cancel")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ApiResponse<PurchaseOrderDto> cancelOrder(@PathVariable Long id) {
        return ApiResponse.ok("Purchase order cancelled", purchaseOrderService.cancelOrder(TenantContext.getTenantId(), id));
    }

    // --- Goods Receipt Notes (GRN) ---

    @GetMapping("/grns")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ApiResponse<List<GrnDto>> listGrns(@RequestParam(required = false) Long locationId) {
        return ApiResponse.ok(grnService.listGrns(TenantContext.getTenantId(), locationId));
    }

    @PostMapping("/grns")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<GrnDto>> receiveGrn(
            @Valid @RequestBody ReceiveGrnRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String username = principal != null ? principal.getUsername() : "SYSTEM";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("GRN received and stock updated", grnService.receiveGrn(TenantContext.getTenantId(), username, request)));
    }

    @GetMapping("/orders/{id}/pdf")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> downloadPurchaseOrderPdf(@PathVariable Long id) {
        byte[] bytes = purchasePdfService.generatePurchaseOrderPdf(TenantContext.getTenantId(), id);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore().mustRevalidate())
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PDF_VALUE)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"purchase_order_" + id + ".pdf\"")
                .body(bytes);
    }

    @GetMapping("/grns/{id}/pdf")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> downloadGrnPdf(@PathVariable Long id) {
        byte[] bytes = purchasePdfService.generateGrnPdf(TenantContext.getTenantId(), id);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore().mustRevalidate())
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PDF_VALUE)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"grn_" + id + ".pdf\"")
                .body(bytes);
    }

    @GetMapping("/grns/{id}/labels/pdf")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> downloadGrnLabelsPdf(@PathVariable Long id) {
        byte[] bytes = purchasePdfService.generateGrnLabelsPdf(TenantContext.getTenantId(), id);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore().mustRevalidate())
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PDF_VALUE)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"grn_" + id + "_labels.pdf\"")
                .body(bytes);
    }

    @GetMapping("/grns/{id}/labels/zpl")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> downloadGrnLabelsZpl(@PathVariable Long id) {
        byte[] bytes = purchasePdfService.generateGrnLabelsZpl(TenantContext.getTenantId(), id);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore().mustRevalidate())
                .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_PLAIN_VALUE)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"grn_" + id + "_labels.zpl\"")
                .body(bytes);
    }

    // --- Supplier Ledger & Payments ---

    @GetMapping("/suppliers/{id}/ledger")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ApiResponse<List<SupplierLedgerEntryDto>> getSupplierLedger(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok(supplierPaymentService.getSupplierLedger(TenantContext.getTenantId(), id, principal));
    }

    @GetMapping("/payments")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ApiResponse<List<SupplierPaymentDto>> listSupplierPayments(
            @RequestParam(required = false) Long supplierId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok(supplierPaymentService.listPayments(TenantContext.getTenantId(), supplierId, principal));
    }

    @PostMapping("/payments")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<SupplierPaymentDto>> recordSupplierPayment(
            @Valid @RequestBody RecordSupplierPaymentRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Supplier payment recorded", supplierPaymentService.recordPayment(TenantContext.getTenantId(), principal, request)));
    }

    // --- Purchase Returns to Suppliers ---

    @GetMapping("/returns")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ApiResponse<List<PurchaseReturnDto>> listPurchaseReturns(
            @RequestParam(required = false) Long locationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok(purchaseReturnService.listReturns(TenantContext.getTenantId(), locationId, principal));
    }

    @PostMapping("/returns")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PurchaseReturnDto>> createPurchaseReturn(
            @Valid @RequestBody CreatePurchaseReturnRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Purchase return recorded", purchaseReturnService.createPurchaseReturn(TenantContext.getTenantId(), principal, request)));
    }
}
