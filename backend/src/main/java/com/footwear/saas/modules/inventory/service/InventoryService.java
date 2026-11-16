package com.footwear.saas.modules.inventory.service;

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
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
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

        ProductVariant variant = productVariantRepository.findByIdAndTenantId(request.getVariantId(), tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Variant not found or does not belong to this shop: " + request.getVariantId()));

        if (inventoryRepository.findByTenantIdAndVariantId(tenantId, request.getVariantId()).isPresent()) {
            throw new IllegalStateException("Opening stock has already been established for variant SKU: " + variant.getSku());
        }

        Inventory inventory = Inventory.builder()
                .tenantId(tenantId)
                .variant(variant)
                .quantity(request.getQuantity())
                .lowStockThreshold(request.getLowStockThreshold())
                .build();

        inventory = inventoryRepository.save(inventory);

        // Record opening stock movement
        StockMovement movement = StockMovement.builder()
                .tenantId(tenantId)
                .variant(variant)
                .movementType("OPENING_STOCK")
                .quantity(request.getQuantity())
                .balanceBefore(0)
                .balanceAfter(request.getQuantity())
                .reason(StringUtils.hasText(request.getNotes()) ? request.getNotes().trim() : "Initial inventory setup")
                .referenceNumber("OPENING-" + variant.getSku())
                .performedBy(username)
                .build();
        stockMovementRepository.save(movement);

        return mapToDto(inventory, getDefaultThreshold(tenantId));
    }

    public InventoryDto stockIn(StockInRequest request, String username) {
        String tenantId = requireTenantId();

        ProductVariant variant = productVariantRepository.findByIdAndTenantId(request.getVariantId(), tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Variant not found: " + request.getVariantId()));

        // Pessimistic write locking on the inventory row prevents concurrent race conditions
        Inventory inventory = inventoryRepository.findByTenantIdAndVariantIdWithLock(tenantId, request.getVariantId())
                .orElseGet(() -> inventoryRepository.save(Inventory.builder()
                        .tenantId(tenantId)
                        .variant(variant)
                        .quantity(0)
                        .build()));

        int balanceBefore = inventory.getQuantity();
        int balanceAfter = balanceBefore + request.getQuantity();
        inventory.setQuantity(balanceAfter);
        inventoryRepository.save(inventory);

        // Record stock in movement
        StockMovement movement = StockMovement.builder()
                .tenantId(tenantId)
                .variant(variant)
                .movementType("STOCK_IN")
                .quantity(request.getQuantity())
                .balanceBefore(balanceBefore)
                .balanceAfter(balanceAfter)
                .reason(request.getReason().trim())
                .referenceNumber(request.getReferenceNumber())
                .performedBy(username)
                .build();
        stockMovementRepository.save(movement);

        return mapToDto(inventory, getDefaultThreshold(tenantId));
    }

    public InventoryDto stockOut(StockOutRequest request, String username) {
        String tenantId = requireTenantId();

        ProductVariant variant = productVariantRepository.findByIdAndTenantId(request.getVariantId(), tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Variant not found: " + request.getVariantId()));

        // Pessimistic write lock
        Inventory inventory = inventoryRepository.findByTenantIdAndVariantIdWithLock(tenantId, request.getVariantId())
                .orElseThrow(() -> new IllegalArgumentException("No inventory record found for variant SKU: " + variant.getSku()));

        int balanceBefore = inventory.getQuantity();
        if (balanceBefore < request.getQuantity()) {
            throw new IllegalArgumentException("Insufficient stock! Available: " + balanceBefore + ", Requested: " + request.getQuantity());
        }

        int balanceAfter = balanceBefore - request.getQuantity();
        inventory.setQuantity(balanceAfter);
        inventoryRepository.save(inventory);

        // Record stock out movement
        StockMovement movement = StockMovement.builder()
                .tenantId(tenantId)
                .variant(variant)
                .movementType("STOCK_OUT")
                .quantity(request.getQuantity())
                .balanceBefore(balanceBefore)
                .balanceAfter(balanceAfter)
                .reason(request.getReason().trim())
                .referenceNumber(request.getReferenceNumber())
                .performedBy(username)
                .build();
        stockMovementRepository.save(movement);

        return mapToDto(inventory, getDefaultThreshold(tenantId));
    }

    public StockAdjustmentDto adjustStock(StockAdjustmentRequest request, String username) {
        String tenantId = requireTenantId();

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
            ProductVariant variant = productVariantRepository.findByIdAndTenantId(itemReq.getVariantId(), tenantId)
                    .orElseThrow(() -> new IllegalArgumentException("Variant not found: " + itemReq.getVariantId()));

            Inventory inventory = inventoryRepository.findByTenantIdAndVariantIdWithLock(tenantId, itemReq.getVariantId())
                    .orElseGet(() -> inventoryRepository.save(Inventory.builder()
                            .tenantId(tenantId)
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

            // Audit Stock Movement
            String movementType = diffQty >= 0 ? "ADJUSTMENT_INCREASE" : "ADJUSTMENT_DECREASE";
            if ("DAMAGED".equalsIgnoreCase(request.getAdjustmentType())) {
                movementType = "DAMAGED";
            } else if ("MISSING".equalsIgnoreCase(request.getAdjustmentType())) {
                movementType = "MISSING";
            }

            StockMovement movement = StockMovement.builder()
                    .tenantId(tenantId)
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
    public Page<InventoryDto> listInventory(Pageable pageable) {
        String tenantId = requireTenantId();
        int defaultThreshold = getDefaultThreshold(tenantId);
        return inventoryRepository.findAllByTenantIdWithDetails(tenantId, pageable)
                .map(inv -> mapToDto(inv, defaultThreshold));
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
        String tenantId = requireTenantId();
        int defaultThreshold = getDefaultThreshold(tenantId);
        return inventoryRepository.findLowStock(tenantId, defaultThreshold).stream()
                .map(inv -> mapToDto(inv, defaultThreshold))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<InventoryDto> getOutOfStockItems() {
        String tenantId = requireTenantId();
        int defaultThreshold = getDefaultThreshold(tenantId);
        return inventoryRepository.findOutOfStock(tenantId).stream()
                .map(inv -> mapToDto(inv, defaultThreshold))
                .toList();
    }

    @Transactional(readOnly = true)
    public InventorySummaryDto getSummary() {
        String tenantId = requireTenantId();
        int defaultThreshold = getDefaultThreshold(tenantId);

        long tracked = inventoryRepository.countByTenantId(tenantId);
        long units = inventoryRepository.sumTotalStockUnits(tenantId);
        BigDecimal valuation = inventoryRepository.calculateTotalStockValuation(tenantId);
        long outOfStock = inventoryRepository.countByTenantIdAndQuantity(tenantId, 0);
        long lowStock = inventoryRepository.countLowStock(tenantId, defaultThreshold);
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
}

