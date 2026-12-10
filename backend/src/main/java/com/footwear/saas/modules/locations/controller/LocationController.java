package com.footwear.saas.modules.locations.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.locations.dto.LocationDtos.*;
import com.footwear.saas.modules.locations.service.LocationService;
import com.footwear.saas.modules.locations.service.StockTransferService;
import com.footwear.saas.multitenancy.TenantContext;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/locations")
public class LocationController {

    private final LocationService locationService;
    private final StockTransferService transferService;

    public LocationController(LocationService locationService, StockTransferService transferService) {
        this.locationService = locationService;
        this.transferService = transferService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ApiResponse<List<LocationDto>> listLocations() {
        return ApiResponse.ok(locationService.listLocations(TenantContext.getTenantId()));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ApiResponse<LocationDto> createLocation(@Valid @RequestBody CreateLocationRequest request) {
        return ApiResponse.ok("Location created", locationService.createLocation(TenantContext.getTenantId(), request));
    }

    @GetMapping("/transfers")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ApiResponse<List<StockTransferDto>> listTransfers() {
        return ApiResponse.ok(transferService.listTransfers(TenantContext.getTenantId()));
    }

    @PostMapping("/transfers")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ApiResponse<StockTransferDto> createTransfer(
            @Valid @RequestBody CreateStockTransferRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok("Stock transfer created",
                transferService.createTransfer(TenantContext.getTenantId(), principal.getUsername(), request));
    }

    @PostMapping("/transfers/{id}/dispatch")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ApiResponse<StockTransferDto> dispatchTransfer(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok("Stock transfer dispatched",
                transferService.dispatchTransfer(TenantContext.getTenantId(), id, principal.getUsername()));
    }

    @PostMapping("/transfers/{id}/receive")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ApiResponse<StockTransferDto> receiveTransfer(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok("Stock transfer received",
                transferService.receiveTransfer(TenantContext.getTenantId(), id, principal.getUsername()));
    }

    @PostMapping("/transfers/{id}/cancel")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ApiResponse<StockTransferDto> cancelTransfer(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok("Stock transfer cancelled",
                transferService.cancelTransfer(TenantContext.getTenantId(), id, principal.getUsername()));
    }

    @GetMapping("/staff-permissions")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ApiResponse<List<StaffLocationPermissionDto>> listStaffLocationPermissions() {
        return ApiResponse.ok(locationService.listStaffLocationPermissions(TenantContext.getTenantId()));
    }

    @PostMapping("/staff-permissions")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ApiResponse<StaffLocationPermissionDto> saveStaffLocationPermission(
            @RequestBody StaffLocationPermissionDto dto
    ) {
        return ApiResponse.ok("Staff location permission saved",
                locationService.saveStaffLocationPermission(TenantContext.getTenantId(), dto));
    }

    @DeleteMapping("/staff-permissions/{userId}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ApiResponse<Void> deleteStaffLocationPermission(@PathVariable Long userId) {
        locationService.deleteStaffLocationPermission(TenantContext.getTenantId(), userId);
        return ApiResponse.ok("Staff location permission cleared", null);
    }
}
