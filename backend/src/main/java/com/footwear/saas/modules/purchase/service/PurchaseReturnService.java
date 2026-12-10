package com.footwear.saas.modules.purchase.service;

import com.footwear.saas.common.exception.ResourceNotFoundException;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.catalog.entity.ProductVariant;
import com.footwear.saas.modules.catalog.repository.ProductVariantRepository;
import com.footwear.saas.modules.inventory.dto.StockOutRequest;
import com.footwear.saas.modules.inventory.service.InventoryService;
import com.footwear.saas.modules.locations.dto.LocationDtos.LocationDto;
import com.footwear.saas.modules.locations.service.LocationService;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.*;
import com.footwear.saas.modules.purchase.entity.PurchaseReturn;
import com.footwear.saas.modules.purchase.entity.PurchaseReturnItem;
import com.footwear.saas.modules.purchase.entity.Supplier;
import com.footwear.saas.modules.purchase.repository.PurchaseReturnRepository;
import com.footwear.saas.modules.purchase.repository.SupplierRepository;
import com.footwear.saas.modules.reports.cache.CacheDomain;
import com.footwear.saas.modules.reports.cache.ReportCacheInvalidator;
import com.footwear.saas.modules.reports.entity.StaffReportPermission;
import com.footwear.saas.modules.reports.repository.StaffReportPermissionRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@Service
public class PurchaseReturnService {

    private final PurchaseReturnRepository purchaseReturnRepository;
    private final SupplierRepository supplierRepository;
    private final ProductVariantRepository variantRepository;
    private final LocationService locationService;
    private final InventoryService inventoryService;
    private final SupplierPaymentService supplierPaymentService;
    private final StaffReportPermissionRepository permissionRepository;
    private final ReportCacheInvalidator reportCacheInvalidator;

    public PurchaseReturnService(
            PurchaseReturnRepository purchaseReturnRepository,
            SupplierRepository supplierRepository,
            ProductVariantRepository variantRepository,
            LocationService locationService,
            InventoryService inventoryService,
            SupplierPaymentService supplierPaymentService,
            StaffReportPermissionRepository permissionRepository,
            ReportCacheInvalidator reportCacheInvalidator
    ) {
        this.purchaseReturnRepository = purchaseReturnRepository;
        this.supplierRepository = supplierRepository;
        this.variantRepository = variantRepository;
        this.locationService = locationService;
        this.inventoryService = inventoryService;
        this.supplierPaymentService = supplierPaymentService;
        this.permissionRepository = permissionRepository;
        this.reportCacheInvalidator = reportCacheInvalidator;
    }

    @Transactional(readOnly = true)
    public List<PurchaseReturnDto> listReturns(String tenantId, Long locationId, UserPrincipal principal) {
        validateAccess(tenantId, principal);
        Long effectiveLoc = locationService.resolveOptionalLocationForUser(tenantId, locationId, principal);
        List<PurchaseReturn> list = effectiveLoc != null
                ? purchaseReturnRepository.findByTenantIdAndLocationIdOrderByCreatedAtDesc(tenantId, effectiveLoc)
                : purchaseReturnRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        return mapReturns(tenantId, list);
    }

    @Transactional
    public PurchaseReturnDto createPurchaseReturn(String tenantId, UserPrincipal principal, CreatePurchaseReturnRequest request) {
        validateAccess(tenantId, principal);
        Long locationId = locationService.resolveAndValidateLocationForUser(tenantId, request.getLocationId(), principal);

        Supplier supplier = supplierRepository.findByIdAndTenantId(request.getSupplierId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found: " + request.getSupplierId()));

        String returnNumber = "PRET-" + LocalDate.now().toString().replace("-", "") + "-"
                + String.format("%04d", purchaseReturnRepository.countByTenantId(tenantId) + 1)
                + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        String username = principal != null ? principal.getUsername() : "SYSTEM";

        PurchaseReturn ret = PurchaseReturn.builder()
                .tenantId(tenantId)
                .returnNumber(returnNumber)
                .supplierId(supplier.getId())
                .grnId(request.getGrnId())
                .locationId(locationId)
                .returnDate(request.getReturnDate() != null ? request.getReturnDate() : LocalDate.now())
                .reason(request.getReason().trim())
                .createdBy(username)
                .build();

        BigDecimal totalAmount = BigDecimal.ZERO;

        for (CreatePurchaseReturnItemRequest itemReq : request.getItems()) {
            ProductVariant variant = variantRepository.findByIdAndTenantId(itemReq.getVariantId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Variant not found: " + itemReq.getVariantId()));

            BigDecimal unitCost = itemReq.getUnitCost() != null
                    ? itemReq.getUnitCost()
                    : (variant.getAvgUnitCost() != null ? variant.getAvgUnitCost() : BigDecimal.ZERO);
            BigDecimal lineTotal = unitCost.multiply(BigDecimal.valueOf(itemReq.getReturnQty()))
                    .setScale(2, RoundingMode.HALF_UP);
            totalAmount = totalAmount.add(lineTotal);

            ret.getItems().add(PurchaseReturnItem.builder()
                    .tenantId(tenantId)
                    .purchaseReturn(ret)
                    .variantId(variant.getId())
                    .returnQty(itemReq.getReturnQty())
                    .unitCost(unitCost)
                    .lineTotal(lineTotal)
                    .build());

            inventoryService.stockOutWithMovementType(
                    StockOutRequest.builder()
                            .variantId(variant.getId())
                            .locationId(locationId)
                            .quantity(itemReq.getReturnQty())
                            .reason("Purchase Return " + returnNumber + ": " + request.getReason().trim())
                            .referenceNumber(returnNumber)
                            .build(),
                    "PURCHASE_RETURN",
                    username
            );
        }

        ret.setTotalAmount(totalAmount);
        PurchaseReturn saved = purchaseReturnRepository.save(ret);

        if (totalAmount.compareTo(BigDecimal.ZERO) > 0) {
            supplierPaymentService.recordPurchaseReturnEntry(
                    tenantId, supplier.getId(), request.getGrnId(), returnNumber, totalAmount, username);
        }

        if (reportCacheInvalidator != null) {
            reportCacheInvalidator.invalidateAfterCommit(
                    tenantId, CacheDomain.INVENTORY, CacheDomain.SCORE, CacheDomain.LOCATIONS);
        }

        return mapReturns(tenantId, List.of(saved)).get(0);
    }

    private void validateAccess(String tenantId, UserPrincipal principal) {
        if (principal == null) return;
        boolean isOwnerOrAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SHOP_OWNER".equals(a.getAuthority()) || "ROLE_SUPER_ADMIN".equals(a.getAuthority()));
        if (isOwnerOrAdmin) return;
        StaffReportPermission perm = permissionRepository.findByTenantIdAndUserId(tenantId, principal.getId()).orElse(null);
        if (perm == null || !Boolean.TRUE.equals(perm.getCanViewPurchases())) {
            throw new AccessDeniedException("Staff does not have permission to access purchase returns");
        }
    }

    private List<PurchaseReturnDto> mapReturns(String tenantId, List<PurchaseReturn> list) {
        if (list.isEmpty()) return List.of();
        Map<Long, String> supNames = new HashMap<>();
        supplierRepository.findByTenantIdOrderByNameAsc(tenantId).forEach(s -> supNames.put(s.getId(), s.getName()));
        Map<Long, String> locNames = new HashMap<>();
        for (LocationDto loc : locationService.listLocations(tenantId)) {
            locNames.put(loc.getId(), loc.getName());
        }
        Set<Long> variantIds = new HashSet<>();
        list.forEach(r -> r.getItems().forEach(i -> variantIds.add(i.getVariantId())));
        Map<Long, ProductVariant> variantMap = new HashMap<>();
        if (!variantIds.isEmpty()) {
            variantRepository.findAllById(variantIds).forEach(v -> variantMap.put(v.getId(), v));
        }

        return list.stream().map(r -> PurchaseReturnDto.builder()
                .id(r.getId())
                .returnNumber(r.getReturnNumber())
                .supplierId(r.getSupplierId())
                .supplierName(supNames.getOrDefault(r.getSupplierId(), "Supplier #" + r.getSupplierId()))
                .grnId(r.getGrnId())
                .locationId(r.getLocationId())
                .locationName(locNames.getOrDefault(r.getLocationId(), "Location #" + r.getLocationId()))
                .returnDate(r.getReturnDate())
                .totalAmount(r.getTotalAmount())
                .reason(r.getReason())
                .createdBy(r.getCreatedBy())
                .createdAt(r.getCreatedAt())
                .items(r.getItems().stream().map(i -> {
                    ProductVariant v = variantMap.get(i.getVariantId());
                    return PurchaseReturnItemDto.builder()
                            .id(i.getId())
                            .variantId(i.getVariantId())
                            .sku(v != null ? v.getSku() : null)
                            .productName(v != null && v.getProduct() != null ? v.getProduct().getName() : null)
                            .returnQty(i.getReturnQty())
                            .unitCost(i.getUnitCost())
                            .lineTotal(i.getLineTotal())
                            .build();
                }).toList())
                .build()).toList();
    }
}
