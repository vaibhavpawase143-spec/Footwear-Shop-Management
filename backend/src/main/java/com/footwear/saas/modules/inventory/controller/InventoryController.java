package com.footwear.saas.modules.inventory.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.inventory.dto.*;
import com.footwear.saas.modules.inventory.service.InventoryService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/inventory")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @PostMapping("/opening-stock")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<InventoryDto>> setOpeningStock(
            @Valid @RequestBody OpeningStockRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String username = principal != null ? principal.getUsername() : "OWNER";
        InventoryDto dto = inventoryService.setOpeningStock(request, username);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Opening stock recorded successfully", dto));
    }

    @PostMapping("/stock-in")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<InventoryDto>> stockIn(
            @Valid @RequestBody StockInRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String username = principal != null ? principal.getUsername() : "STAFF";
        InventoryDto dto = inventoryService.stockIn(request, username);
        return ResponseEntity.ok(ApiResponse.ok("Stock In processed successfully", dto));
    }

    @PostMapping("/stock-out")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<InventoryDto>> stockOut(
            @Valid @RequestBody StockOutRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String username = principal != null ? principal.getUsername() : "STAFF";
        InventoryDto dto = inventoryService.stockOut(request, username);
        return ResponseEntity.ok(ApiResponse.ok("Stock Out processed successfully", dto));
    }

    @PostMapping("/adjustments")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<StockAdjustmentDto>> adjustStock(
            @Valid @RequestBody StockAdjustmentRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String username = principal != null ? principal.getUsername() : "OWNER";
        StockAdjustmentDto dto = inventoryService.adjustStock(request, username);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Stock adjustment processed successfully", dto));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Page<InventoryDto>>> listInventory(
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(inventoryService.listInventory(pageable)));
    }

    @GetMapping("/products/{productId}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<InventoryDto>>> getProductInventory(@PathVariable Long productId) {
        return ResponseEntity.ok(ApiResponse.ok(inventoryService.getProductInventory(productId)));
    }

    @GetMapping("/low-stock")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<InventoryDto>>> getLowStockItems() {
        return ResponseEntity.ok(ApiResponse.ok(inventoryService.getLowStockItems()));
    }

    @GetMapping("/out-of-stock")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<InventoryDto>>> getOutOfStockItems() {
        return ResponseEntity.ok(ApiResponse.ok(inventoryService.getOutOfStockItems()));
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<InventorySummaryDto>> getSummary() {
        return ResponseEntity.ok(ApiResponse.ok(inventoryService.getSummary()));
    }

    @GetMapping("/movements")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Page<StockMovementDto>>> listMovements(
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(inventoryService.listMovements(pageable)));
    }

    @GetMapping("/movements/variants/{variantId}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<StockMovementDto>>> listMovementsForVariant(
            @PathVariable Long variantId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(inventoryService.listMovementsForVariant(variantId)));
    }
}

