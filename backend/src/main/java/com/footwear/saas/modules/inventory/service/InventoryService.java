package com.footwear.saas.modules.inventory.service;

import com.footwear.saas.common.exception.ResourceConflictException;
import com.footwear.saas.common.exception.ResourceNotFoundException;
import com.footwear.saas.modules.catalog.entity.ProductVariant;
import com.footwear.saas.modules.catalog.repository.ProductVariantRepository;
import com.footwear.saas.modules.inventory.dto.*;
import com.footwear.saas.modules.inventory.entity.Inventory;
import com.footwear.saas.modules.inventory.entity.StockAdjustment;
import com.footwear.saas.modules.inventory.entity.StockAdjustmentItem;
import com.footwear.saas.modules.inventory.entity.StockMovement;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.inventory.repository.StockAdjustmentItemRepository;
import com.footwear.saas.modules.inventory.repository.StockAdjustmentRepository;
import com.footwear.saas.modules.inventory.repository.StockMovementRepository;
import com.footwear.saas.modules.tenant.entity.TenantSettings;
import com.footwear.saas.modules.tenant.repository.TenantSettingsRepository;
import com.footwear.saas.multitenancy.TenantContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class InventoryService {

    private final InventoryRepository inventoryRepository;
    private final StockMovementRepository stockMovementRepository;
    private final StockAdjustmentRepository stockAdjustmentRepository;
    private final StockAdjustmentItemRepository stockAdjustmentItemRepository;
    private final ProductVariantRepository productVariantRepository;
    private final TenantSettingsRepository tenantSettingsRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.footwear.saas.modules.reports.cache.ReportCacheInvalidator reportCacheInvalidator;

    @org.springframework.beans.factory.annotation.Autowired
    private com.footwear.saas.modules.locations.service.LocationService locationService;

    public InventoryService(
            InventoryRepository inventoryRepository,
            StockMovementRepository stockMovementRepository,
            StockAdjustmentRepository stockAdjustmentRepository,
            StockAdjustmentItemRepository stockAdjustmentItemRepository,
            ProductVariantRepository productVariantRepository,
            TenantSettingsRepository tenantSettingsRepository
    ) {
        this.inventoryRepository = inventoryRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.stockAdjustmentRepository = stockAdjustmentRepository;
        this.stockAdjustmentItemRepository = stockAdjustmentItemRepository;
        this.productVariantRepository = productVariantRepository;
        this.tenantSettingsRepository = tenantSettingsRepository;
    }

    public InventoryDto setOpeningStock(OpeningStockRequest request, String username) {
        String tenantId = requireTenantId();
        Long locationId = locationService.resolveLocationId(tenantId, request.getLocationId());

        // 1. Pessimistic lock on parent ProductVariant serializes concurrent initialization
        ProductVariant variant = productVariantRepository.findByIdAndTenantIdWithLock(request.getVariantId(), tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Variant not found or does not belong to this shop: " + request.getVariantId()));

        // 2. Reject archived product or variant
        if ("ARCHIVED".equalsIgnoreCase(variant.getStatus()) ||
                (variant.getProduct() != null && "ARCHIVED".equalsIgnoreCase(variant.getProduct().getStatus()))) {
            throw new ResourceConflictException("Cannot perform inventory operations on archived product variant: " + variant.getSku());
        }

        // 3. Opening stock eligibility is determined by absence of an OPENING_STOCK movement at this location
        if (stockMovementRepository.existsByTenantIdAndLocationIdAndVariantIdAndMovementType(tenantId, locationId, request.getVariantId(), "OPENING_STOCK")) {
            throw new IllegalStateException("Opening stock has already been established for variant SKU: " + variant.getSku());
        }

        // 4. Update existing inventory row if created earlier by stock-in, or create fresh
        Inventory inventory = inventoryRepository.findByTenantIdAndLocationIdAndVariantIdWithLock(tenantId, locationId, request.getVariantId()).orElse(null);
        int balanceBefore = 0;
        int balanceAfter = request.getQuantity();

        if (inventory != null) {
            balanceBefore = inventory.getQuantity();
            balanceAfter = balanceBefore + request.getQuantity();
            inventory.setQuantity(balanceAfter);
            if (request.getLowStockThreshold() != null) {
                inventory.setLowStockThreshold(request.getLowStockThreshold());
            }
        } else {
            inventory = Inventory.builder()
                    .tenantId(tenantId)
                    .locationId(locationId)
                    .variant(variant)
                    .quantity(request.getQuantity())
                    .lowStockThreshold(request.getLowStockThreshold())
                    .build();
        }

        inventory = inventoryRepository.save(inventory);

        // 5. Record opening stock movement
        StockMovement movement = StockMovement.builder()
                .tenantId(tenantId)
                .locationId(locationId)
                .variant(variant)
                .movementType("OPENING_STOCK")
                .quantity(request.getQuantity())
                .balanceBefore(balanceBefore)
                .balanceAfter(balanceAfter)
                .reason(StringUtils.hasText(request.getNotes()) ? request.getNotes().trim() : "Initial inventory setup")
                .referenceNumber("OPENING-" + variant.getSku())
                .performedBy(username)
                .build();
        stockMovementRepository.save(movement);
        if (reportCacheInvalidator != null) {
            reportCacheInvalidator.invalidateAfterCommit(
                    tenantId,
                    com.footwear.saas.modules.reports.cache.CacheDomain.INVENTORY,
                    com.footwear.saas.modules.reports.cache.CacheDomain.SCORE
            );
        }

        return mapToDto(inventory, getDefaultThreshold(tenantId));
    }

    public InventoryDto stockIn(StockInRequest request, String username) {
        return stockInWithMovementType(request, "STOCK_IN", username);
    }

    public InventoryDto stockInWithMovementType(StockInRequest request, String movementType, String username) {
        String tenantId = requireTenantId();
        Long locationId = locationService.resolveLocationId(tenantId, request.getLocationId());

        // 1. Pessimistic lock on parent ProductVariant serializes concurrent initialization
        ProductVariant variant = productVariantRepository.findByIdAndTenantIdWithLock(request.getVariantId(), tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Variant not found: " + request.getVariantId()));

        // 2. Reject archived product or variant
        if ("ARCHIVED".equalsIgnoreCase(variant.getStatus()) ||
                (variant.getProduct() != null && "ARCHIVED".equalsIgnoreCase(variant.getProduct().getStatus()))) {
            throw new ResourceConflictException("Cannot perform inventory operations on archived product variant: " + variant.getSku());
        }

        // 3. Pessimistic write locking on the inventory row prevents concurrent race conditions
        Inventory inventory = inventoryRepository.findByTenantIdAndLocationIdAndVariantIdWithLock(tenantId, locationId, request.getVariantId())
                .orElseGet(() -> inventoryRepository.saveAndFlush(Inventory.builder()
                        .tenantId(tenantId)
                        .locationId(locationId)
                        .variant(variant)
                        .quantity(0)
                        .build()));

        int balanceBefore = inventory.getQuantity();
        int balanceAfter = balanceBefore + request.getQuantity();
        inventory.setQuantity(balanceAfter);
        inventoryRepository.save(inventory);

        // 4. Record stock in movement
        StockMovement movement = StockMovement.builder()
                .tenantId(tenantId)
                .locationId(locationId)
                .variant(variant)
                .movementType(movementType != null && !movementType.isBlank() ? movementType.trim().toUpperCase() : "STOCK_IN")
                .quantity(request.getQuantity())
                .balanceBefore(balanceBefore)
                .balanceAfter(balanceAfter)
                .reason(request.getReason().trim())
                .referenceNumber(request.getReferenceNumber())
                .performedBy(username)
                .build();
        stockMovementRepository.save(movement);
        if (reportCacheInvalidator != null) {
            reportCacheInvalidator.invalidateAfterCommit(
                    tenantId,
                    com.footwear.saas.modules.reports.cache.CacheDomain.INVENTORY,
                    com.footwear.saas.modules.reports.cache.CacheDomain.SCORE
            );
        }

        return mapToDto(inventory, getDefaultThreshold(tenantId));
    }

    public InventoryDto stockOut(StockOutRequest request, String username) {
        return stockOutWithMovementType(request, "STOCK_OUT", username);
    }

    public InventoryDto stockOutWithMovementType(StockOutRequest request, String movementType, String username) {
        String tenantId = requireTenantId();
        Long locationId = locationService.resolveLocationId(tenantId, request.getLocationId());

        // 1. Pessimistic lock on parent ProductVariant
        ProductVariant variant = productVariantRepository.findByIdAndTenantIdWithLock(request.getVariantId(), tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Variant not found: " + request.getVariantId()));

        // 2. Reject archived product or variant
        if ("ARCHIVED".equalsIgnoreCase(variant.getStatus()) ||
                (variant.getProduct() != null && "ARCHIVED".equalsIgnoreCase(variant.getProduct().getStatus()))) {
            throw new ResourceConflictException("Cannot perform inventory operations on archived product variant: " + variant.getSku());
        }

        // 3. Pessimistic write lock
        Inventory inventory = inventoryRepository.findByTenantIdAndLocationIdAndVariantIdWithLock(tenantId, locationId, request.getVariantId())
                .orElseThrow(() -> new IllegalArgumentException("No inventory record found for variant SKU: " + variant.getSku()));

        int balanceBefore = inventory.getQuantity();
        if (balanceBefore < request.getQuantity()) {
            throw new IllegalArgumentException("Insufficient stock! Available: " + balanceBefore + ", Requested: " + request.getQuantity());
        }

        int balanceAfter = balanceBefore - request.getQuantity();
        inventory.setQuantity(balanceAfter);
        inventoryRepository.save(inventory);

        // 4. Record stock out movement
        StockMovement movement = StockMovement.builder()
                .tenantId(tenantId)
                .locationId(locationId)
                .variant(variant)
                .movementType(movementType != null && !movementType.isBlank() ? movementType.trim().toUpperCase() : "STOCK_OUT")
                .quantity(request.getQuantity())
                .balanceBefore(balanceBefore)
                .balanceAfter(balanceAfter)
                .reason(request.getReason().trim())
                .referenceNumber(request.getReferenceNumber())
                .performedBy(username)
                .build();
        stockMovementRepository.save(movement);
        if (reportCacheInvalidator != null) {
            reportCacheInvalidator.invalidateAfterCommit(
                    tenantId,
                    com.footwear.saas.modules.reports.cache.CacheDomain.INVENTORY,
                    com.footwear.saas.modules.reports.cache.CacheDomain.SCORE
            );
        }

        return mapToDto(inventory, getDefaultThreshold(tenantId));
    }

    public StockAdjustmentDto adjustStock(StockAdjustmentRequest request, String username) {
        String tenantId = requireTenantId();
        Long locationId = locationService.resolveLocationId(tenantId, request.getLocationId());

        // 1. Validate that no duplicate variant IDs are provided in adjustment items
        Set<Long> seenVariantIds = new HashSet<>();
        for (StockAdjustmentItemRequest itemReq : request.getItems()) {
            if (!seenVariantIds.add(itemReq.getVariantId())) {
                throw new IllegalArgumentException("Duplicate variant ID found in adjustment items: " + itemReq.getVariantId());
            }
        }

        String adjNumber = "ADJ-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();

        StockAdjustment adjustment = StockAdjustment.builder()
                .tenantId(tenantId)
                .adjustmentNumber(adjNumber)
                .adjustmentType(request.getAdjustmentType().trim().toUpperCase())
                .reason(request.getReason().trim())
                .notes(request.getNotes())
                .status("COMPLETED")
                .performedBy(username)
                .build();

        adjustment = stockAdjustmentRepository.save(adjustment);

        List<StockAdjustmentItemDto> itemDtos = new ArrayList<>();

        for (StockAdjustmentItemRequest itemReq : request.getItems()) {
            // Lock parent variant
            ProductVariant variant = productVariantRepository.findByIdAndTenantIdWithLock(itemReq.getVariantId(), tenantId)
                    .orElseThrow(() -> new IllegalArgumentException("Variant not found: " + itemReq.getVariantId()));

            // Reject archived variant or product
            if ("ARCHIVED".equalsIgnoreCase(variant.getStatus()) ||
                    (variant.getProduct() != null && "ARCHIVED".equalsIgnoreCase(variant.getProduct().getStatus()))) {
                throw new ResourceConflictException("Cannot perform inventory operations on archived product variant: " + variant.getSku());
            }

            Inventory inventory = inventoryRepository.findByTenantIdAndLocationIdAndVariantIdWithLock(tenantId, locationId, itemReq.getVariantId())
                    .orElseGet(() -> inventoryRepository.saveAndFlush(Inventory.builder()
                            .tenantId(tenantId)
                            .locationId(locationId)
                            .variant(variant)
                            .quantity(0)
                            .build()));

            int systemQty = inventory.getQuantity();
            int physicalQty = itemReq.getPhysicalQuantity();
            int diffQty = physicalQty - systemQty;

            inventory.setQuantity(physicalQty);
            inventoryRepository.save(inventory);

            StockAdjustmentItem adjItem = StockAdjustmentItem.builder()
                    .adjustment(adjustment)
                    .tenantId(tenantId)
                    .variant(variant)
                    .systemQuantity(systemQty)
                    .physicalQuantity(physicalQty)
                    .differenceQuantity(diffQty)
                    .notes(itemReq.getNotes())
                    .build();
            stockAdjustmentItemRepository.save(adjItem);

            // Audit Stock Movement: ONLY if diffQty != 0 (skip 0-quantity movements)
            if (diffQty != 0) {
                String movementType = diffQty > 0 ? "ADJUSTMENT_INCREASE" : "ADJUSTMENT_DECREASE";
                if ("DAMAGED".equalsIgnoreCase(request.getAdjustmentType())) {
                    movementType = "DAMAGED";
                } else if ("MISSING".equalsIgnoreCase(request.getAdjustmentType())) {
                    movementType = "MISSING";
                }

                StockMovement movement = StockMovement.builder()
                        .tenantId(tenantId)
                        .locationId(locationId)
                        .variant(variant)
                        .movementType(movementType)
                        .quantity(Math.abs(diffQty))
                        .balanceBefore(systemQty)
                        .balanceAfter(physicalQty)
                        .reason(request.getReason() + (itemReq.getNotes() != null ? " - " + itemReq.getNotes() : ""))
                        .referenceNumber(adjNumber)
                        .performedBy(username)
                        .build();
                stockMovementRepository.save(movement);
            }

            itemDtos.add(StockAdjustmentItemDto.builder()
                    .id(adjItem.getId())
                    .variantId(variant.getId())
                    .productName(variant.getProduct().getName())
                    .articleNumber(variant.getProduct().getArticleNumber())
                    .sizeValue(variant.getSizeValue())
                    .color(variant.getColor())
                    .sku(variant.getSku())
                    .systemQuantity(systemQty)
                    .physicalQuantity(physicalQty)
                    .differenceQuantity(diffQty)
                    .notes(itemReq.getNotes())
                    .build());
        }

        if (reportCacheInvalidator != null) {
            reportCacheInvalidator.invalidateAfterCommit(
                    tenantId,
                    com.footwear.saas.modules.reports.cache.CacheDomain.INVENTORY,
                    com.footwear.saas.modules.reports.cache.CacheDomain.SCORE
            );
        }

        return StockAdjustmentDto.builder()
                .id(adjustment.getId())
                .adjustmentNumber(adjustment.getAdjustmentNumber())
                .adjustmentType(adjustment.getAdjustmentType())
                .reason(adjustment.getReason())
                .notes(adjustment.getNotes())
                .status(adjustment.getStatus())
                .performedBy(adjustment.getPerformedBy())
                .items(itemDtos)
                .createdAt(adjustment.getCreatedAt())
                .updatedAt(adjustment.getUpdatedAt())
                .build();
    }

    @Transactional(readOnly = true)
    public Page<StockAdjustmentDto> listAdjustments(String search, Pageable pageable) {
        String tenantId = requireTenantId();
        return stockAdjustmentRepository.searchByTenantId(tenantId, search, pageable)
                .map(adj -> mapAdjustmentToDto(adj, false));
    }

    @Transactional(readOnly = true)
    public StockAdjustmentDto getAdjustmentById(Long id) {
        String tenantId = requireTenantId();
        StockAdjustment adjustment = stockAdjustmentRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Stock adjustment not found: " + id));
        return mapAdjustmentToDto(adjustment, true);
    }

    @Transactional(readOnly = true)
    public Page<InventoryDto> listInventory(Pageable pageable) {
        return listInventory(pageable, null);
    }

    @Transactional(readOnly = true)
    public Page<InventoryDto> listInventory(Pageable pageable, Long locationId) {
        String tenantId = requireTenantId();
        Long effectiveLocationId = locationService.resolveOptionalLocationForCurrentUser(tenantId, locationId);
        int defaultThreshold = getDefaultThreshold(tenantId);
        Page<Inventory> page = effectiveLocationId != null
                ? inventoryRepository.findAllByTenantIdAndLocationIdWithDetails(tenantId, effectiveLocationId, pageable)
                : inventoryRepository.findAllByTenantIdWithDetails(tenantId, pageable);
        return page.map(inv -> mapToDto(inv, defaultThreshold));
    }

    @Transactional(readOnly = true)
    public List<InventoryDto> getProductInventory(Long productId) {
        String tenantId = requireTenantId();
        int defaultThreshold = getDefaultThreshold(tenantId);
        return inventoryRepository.findAllByTenantIdAndProductId(tenantId, productId).stream()
                .map(inv -> mapToDto(inv, defaultThreshold))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<InventoryDto> getLowStockItems() {
        return getLowStockItems(null);
    }

    @Transactional(readOnly = true)
    public List<InventoryDto> getLowStockItems(Long locationId) {
        String tenantId = requireTenantId();
        Long effectiveLocationId = locationService.resolveOptionalLocationForCurrentUser(tenantId, locationId);
        int defaultThreshold = getDefaultThreshold(tenantId);
        List<Inventory> items = effectiveLocationId != null
                ? inventoryRepository.findLowStockByLocation(tenantId, effectiveLocationId, defaultThreshold)
                : inventoryRepository.findLowStock(tenantId, defaultThreshold);
        return items.stream().map(inv -> mapToDto(inv, defaultThreshold)).toList();
    }

    @Transactional(readOnly = true)
    public List<InventoryDto> getOutOfStockItems() {
        return getOutOfStockItems(null);
    }

    @Transactional(readOnly = true)
    public List<InventoryDto> getOutOfStockItems(Long locationId) {
        String tenantId = requireTenantId();
        Long effectiveLocationId = locationService.resolveOptionalLocationForCurrentUser(tenantId, locationId);
        int defaultThreshold = getDefaultThreshold(tenantId);
        List<Inventory> items = effectiveLocationId != null
                ? inventoryRepository.findOutOfStockByLocation(tenantId, effectiveLocationId)
                : inventoryRepository.findOutOfStock(tenantId);
        return items.stream().map(inv -> mapToDto(inv, defaultThreshold)).toList();
    }

    @Transactional(readOnly = true)
    public InventorySummaryDto getSummary(boolean isStaffOnly) {
        return getSummary(isStaffOnly, null);
    }

    @Transactional(readOnly = true)
    public InventorySummaryDto getSummary(boolean isStaffOnly, Long locationId) {
        String tenantId = requireTenantId();
        Long effectiveLocationId = locationService.resolveOptionalLocationForCurrentUser(tenantId, locationId);
        int defaultThreshold = getDefaultThreshold(tenantId);

        long tracked = effectiveLocationId != null
                ? inventoryRepository.countByTenantIdAndLocationId(tenantId, effectiveLocationId)
                : inventoryRepository.countByTenantId(tenantId);
        long units = effectiveLocationId != null
                ? inventoryRepository.sumTotalStockUnitsByLocation(tenantId, effectiveLocationId)
                : inventoryRepository.sumTotalStockUnits(tenantId);
        BigDecimal valuation = isStaffOnly ? null : (effectiveLocationId != null
                ? inventoryRepository.calculateTotalStockValuationByLocation(tenantId, effectiveLocationId)
                : inventoryRepository.calculateTotalStockValuation(tenantId));
        long outOfStock = effectiveLocationId != null
                ? inventoryRepository.countByTenantIdAndLocationIdAndQuantity(tenantId, effectiveLocationId, 0)
                : inventoryRepository.countByTenantIdAndQuantity(tenantId, 0);
        long lowStock = effectiveLocationId != null
                ? inventoryRepository.countLowStockByLocation(tenantId, effectiveLocationId, defaultThreshold)
                : inventoryRepository.countLowStock(tenantId, defaultThreshold);
        long inStock = Math.max(0, tracked - outOfStock - lowStock);

        return InventorySummaryDto.builder()
                .totalTrackedVariants(tracked)
                .totalStockUnits(units)
                .totalValuation(valuation)
                .inStockCount(inStock)
                .lowStockCount(lowStock)
                .outOfStockCount(outOfStock)
                .build();
    }

    @Transactional(readOnly = true)
    public InventorySummaryDto getSummary() {
        return getSummary(false);
    }

    @Transactional(readOnly = true)
    public Page<StockMovementDto> listMovements(Pageable pageable) {
        String tenantId = requireTenantId();
        return stockMovementRepository.findAllByTenantIdWithDetails(tenantId, pageable)
                .map(this::mapMovementToDto);
    }

    @Transactional(readOnly = true)
    public List<StockMovementDto> listMovementsForVariant(Long variantId) {
        String tenantId = requireTenantId();
        return stockMovementRepository.findAllByTenantIdAndVariantIdWithDetails(tenantId, variantId).stream()
                .map(this::mapMovementToDto)
                .toList();
    }

    private int getDefaultThreshold(String tenantId) {
        return tenantSettingsRepository.findById(tenantId)
                .map(TenantSettings::getLowStockAlertThreshold)
                .orElse(5);
    }

    private String requireTenantId() {
        String tenantId = TenantContext.getTenantId();
        if (!StringUtils.hasText(tenantId)) {
            throw new IllegalStateException("Tenant context is required for inventory operations");
        }
        return tenantId;
    }

    public InventoryDto mapToDto(Inventory inventory, int defaultThreshold) {
        ProductVariant variant = inventory.getVariant();
        int effectiveThreshold = inventory.getLowStockThreshold() != null
                ? inventory.getLowStockThreshold()
                : defaultThreshold;

        String status = "IN_STOCK";
        if (inventory.getQuantity() <= 0) {
            status = "OUT_OF_STOCK";
        } else if (inventory.getQuantity() <= effectiveThreshold) {
            status = "LOW_STOCK";
        }

        return InventoryDto.builder()
                .id(inventory.getId())
                .variantId(variant.getId())
                .productId(variant.getProduct().getId())
                .productName(variant.getProduct().getName())
                .articleNumber(variant.getProduct().getArticleNumber())
                .brandName(variant.getProduct().getBrand() != null ? variant.getProduct().getBrand().getName() : null)
                .sizeSystemCode(variant.getSizeSystem().getCode())
                .sizeValue(variant.getSizeValue())
                .color(variant.getColor())
                .sku(variant.getSku())
                .barcode(variant.getBarcode())
                .sellingPrice(variant.getSellingPrice())
                .mrp(variant.getMrp())
                .quantity(inventory.getQuantity())
                .lowStockThreshold(effectiveThreshold)
                .status(status)
                .updatedAt(inventory.getUpdatedAt())
                .build();
    }

    public StockMovementDto mapMovementToDto(StockMovement sm) {
        ProductVariant variant = sm.getVariant();
        return StockMovementDto.builder()
                .id(sm.getId())
                .variantId(variant.getId())
                .productName(variant.getProduct().getName())
                .articleNumber(variant.getProduct().getArticleNumber())
                .brandName(variant.getProduct().getBrand() != null ? variant.getProduct().getBrand().getName() : null)
                .sizeSystemCode(variant.getSizeSystem().getCode())
                .sizeValue(variant.getSizeValue())
                .color(variant.getColor())
                .sku(variant.getSku())
                .barcode(variant.getBarcode())
                .movementType(sm.getMovementType())
                .quantity(sm.getQuantity())
                .balanceBefore(sm.getBalanceBefore())
                .balanceAfter(sm.getBalanceAfter())
                .reason(sm.getReason())
                .referenceNumber(sm.getReferenceNumber())
                .performedBy(sm.getPerformedBy())
                .createdAt(sm.getCreatedAt())
                .build();
    }

    private StockAdjustmentDto mapAdjustmentToDto(StockAdjustment adj, boolean fetchItems) {
        List<StockAdjustmentItemDto> itemDtos = new ArrayList<>();
        if (fetchItems) {
            List<StockAdjustmentItem> items = stockAdjustmentItemRepository.findAllByAdjustmentIdAndTenantIdWithDetails(
                    adj.getId(), adj.getTenantId()
            );
            itemDtos = items.stream().map(this::mapAdjustmentItemToDto).toList();
        }

        return StockAdjustmentDto.builder()
                .id(adj.getId())
                .adjustmentNumber(adj.getAdjustmentNumber())
                .adjustmentType(adj.getAdjustmentType())
                .reason(adj.getReason())
                .notes(adj.getNotes())
                .status(adj.getStatus())
                .performedBy(adj.getPerformedBy())
                .items(itemDtos)
                .createdAt(adj.getCreatedAt())
                .updatedAt(adj.getUpdatedAt())
                .build();
    }

    private StockAdjustmentItemDto mapAdjustmentItemToDto(StockAdjustmentItem item) {
        ProductVariant v = item.getVariant();
        return StockAdjustmentItemDto.builder()
                .id(item.getId())
                .variantId(v.getId())
                .productName(v.getProduct().getName())
                .articleNumber(v.getProduct().getArticleNumber())
                .sizeValue(v.getSizeValue())
                .color(v.getColor())
                .sku(v.getSku())
                .systemQuantity(item.getSystemQuantity())
                .physicalQuantity(item.getPhysicalQuantity())
                .differenceQuantity(item.getDifferenceQuantity())
                .notes(item.getNotes())
                .build();
    }
}
