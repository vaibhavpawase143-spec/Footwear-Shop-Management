package com.footwear.saas.modules.locations.service;

import com.footwear.saas.modules.catalog.entity.ProductVariant;
import com.footwear.saas.modules.catalog.repository.ProductVariantRepository;
import com.footwear.saas.modules.inventory.entity.Inventory;
import com.footwear.saas.modules.inventory.entity.StockMovement;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.inventory.repository.StockMovementRepository;
import com.footwear.saas.modules.locations.dto.LocationDtos.*;
import com.footwear.saas.modules.locations.entity.Location;
import com.footwear.saas.modules.locations.entity.StockTransfer;
import com.footwear.saas.modules.locations.entity.StockTransferItem;
import com.footwear.saas.modules.locations.repository.LocationRepository;
import com.footwear.saas.modules.locations.repository.StockTransferRepository;
import com.footwear.saas.modules.reports.cache.CacheDomain;
import com.footwear.saas.modules.reports.cache.ReportCacheInvalidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class StockTransferService {

    private final StockTransferRepository transferRepository;
    private final LocationRepository locationRepository;
    private final ProductVariantRepository variantRepository;
    private final InventoryRepository inventoryRepository;
    private final StockMovementRepository stockMovementRepository;
    private final ReportCacheInvalidator reportCacheInvalidator;

    public StockTransferService(
            StockTransferRepository transferRepository,
            LocationRepository locationRepository,
            ProductVariantRepository variantRepository,
            InventoryRepository inventoryRepository,
            StockMovementRepository stockMovementRepository,
            ReportCacheInvalidator reportCacheInvalidator
    ) {
        this.transferRepository = transferRepository;
        this.locationRepository = locationRepository;
        this.variantRepository = variantRepository;
        this.inventoryRepository = inventoryRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.reportCacheInvalidator = reportCacheInvalidator;
    }

    @Transactional(readOnly = true)
    public List<StockTransferDto> listTransfers(String tenantId) {
        return listTransfers(tenantId, null);
    }

    @Transactional(readOnly = true)
    public List<StockTransferDto> listTransfers(String tenantId, Long locationId) {
        Map<Long, String> locNames = loadLocationNames(tenantId);
        return transferRepository.findByTenantIdOrderByCreatedAtDescIdDesc(tenantId)
                .stream()
                .filter(t -> locationId == null
                        || Objects.equals(t.getSourceLocationId(), locationId)
                        || Objects.equals(t.getDestinationLocationId(), locationId))
                .map(t -> mapToDto(t, locNames))
                .toList();
    }

    @Transactional(readOnly = true)
    public StockTransferSummaryDto generateTransferSummary(String tenantId, Long locationId) {
        List<StockTransfer> transfers = transferRepository.findByTenantIdOrderByCreatedAtDescIdDesc(tenantId).stream()
                .filter(t -> locationId == null
                        || Objects.equals(t.getSourceLocationId(), locationId)
                        || Objects.equals(t.getDestinationLocationId(), locationId))
                .toList();

        long pendingCount = 0, inTransitCount = 0, receivedCount = 0, cancelledCount = 0;
        long pendingUnits = 0, inTransitUnits = 0, receivedUnits = 0;

        for (StockTransfer t : transfers) {
            long units = t.getItems().stream().mapToLong(StockTransferItem::getQuantity).sum();
            switch (t.getStatus()) {
                case "PENDING" -> { pendingCount++; pendingUnits += units; }
                case "IN_TRANSIT" -> { inTransitCount++; inTransitUnits += units; }
                case "RECEIVED" -> { receivedCount++; receivedUnits += units; }
                case "CANCELLED" -> cancelledCount++;
                default -> { }
            }
        }

        return StockTransferSummaryDto.builder()
                .tenantId(tenantId)
                .locationId(locationId)
                .totalTransfers(transfers.size())
                .pendingCount(pendingCount)
                .inTransitCount(inTransitCount)
                .receivedCount(receivedCount)
                .cancelledCount(cancelledCount)
                .pendingUnits(pendingUnits)
                .inTransitUnits(inTransitUnits)
                .receivedUnits(receivedUnits)
                .build();
    }

    @Transactional
    public StockTransferDto createTransfer(String tenantId, String username, CreateStockTransferRequest request) {
        if (Objects.equals(request.getSourceLocationId(), request.getDestinationLocationId())) {
            throw new IllegalArgumentException("Source and destination locations must be different");
        }
        Location source = locationRepository.findByIdAndTenantId(request.getSourceLocationId(), tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Source location not found"));
        Location dest = locationRepository.findByIdAndTenantId(request.getDestinationLocationId(), tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Destination location not found"));

        if (!Boolean.TRUE.equals(source.getIsActive()) || !Boolean.TRUE.equals(dest.getIsActive())) {
            throw new IllegalStateException("Both source and destination locations must be active");
        }

        String transferNumber = "TRF-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        StockTransfer transfer = StockTransfer.builder()
                .tenantId(tenantId)
                .transferNumber(transferNumber)
                .sourceLocationId(source.getId())
                .destinationLocationId(dest.getId())
                .status("PENDING")
                .notes(request.getNotes())
                .createdBy(username)
                .build();

        for (CreateStockTransferItemRequest itemReq : request.getItems()) {
            ProductVariant variant = variantRepository.findByIdAndTenantId(itemReq.getVariantId(), tenantId)
                    .orElseThrow(() -> new IllegalArgumentException("Variant not found: " + itemReq.getVariantId()));
            transfer.getItems().add(StockTransferItem.builder()
                    .tenantId(tenantId)
                    .transfer(transfer)
                    .variant(variant)
                    .quantity(itemReq.getQuantity())
                    .build());
        }

        StockTransfer saved = transferRepository.save(transfer);
        reportCacheInvalidator.invalidateAfterCommit(tenantId, CacheDomain.TRANSFERS);
        return mapToDto(saved, Map.of(source.getId(), source.getName(), dest.getId(), dest.getName()));
    }

    @Transactional
    public StockTransferDto dispatchTransfer(String tenantId, Long transferId, String username) {
        StockTransfer transfer = getTransferOrThrow(tenantId, transferId);
        if (!"PENDING".equals(transfer.getStatus())) {
            throw new IllegalStateException("Only PENDING transfers can be dispatched. Current status: " + transfer.getStatus());
        }

        for (StockTransferItem item : transfer.getItems()) {
            Inventory srcInv = inventoryRepository
                    .findByTenantIdAndLocationIdAndVariantIdWithLock(tenantId, transfer.getSourceLocationId(), item.getVariant().getId())
                    .orElseThrow(() -> new IllegalStateException("Insufficient stock at source location for variant " + item.getVariant().getSku()));

            int before = srcInv.getQuantity();
            if (before < item.getQuantity()) {
                throw new IllegalStateException("Insufficient stock at source location for variant " + item.getVariant().getSku()
                        + " (available: " + before + ", requested: " + item.getQuantity() + ")");
            }
            int after = before - item.getQuantity();
            srcInv.setQuantity(after);
            inventoryRepository.save(srcInv);

            stockMovementRepository.save(StockMovement.builder()
                    .tenantId(tenantId)
                    .locationId(transfer.getSourceLocationId())
                    .variant(item.getVariant())
                    .movementType("TRANSFER_OUT")
                    .quantity(-item.getQuantity())
                    .balanceBefore(before)
                    .balanceAfter(after)
                    .reason("Dispatched transfer " + transfer.getTransferNumber())
                    .referenceNumber(transfer.getTransferNumber())
                    .performedBy(username)
                    .build());
        }

        transfer.setStatus("IN_TRANSIT");
        transfer.setDispatchedAt(Instant.now());
        StockTransfer saved = transferRepository.save(transfer);

        reportCacheInvalidator.invalidateAfterCommit(tenantId, CacheDomain.INVENTORY, CacheDomain.TRANSFERS, CacheDomain.SCORE);
        return mapToDto(saved, loadLocationNames(tenantId));
    }

    @Transactional
    public StockTransferDto receiveTransfer(String tenantId, Long transferId, String username) {
        StockTransfer transfer = getTransferOrThrow(tenantId, transferId);
        if (!"IN_TRANSIT".equals(transfer.getStatus())) {
            throw new IllegalStateException("Only IN_TRANSIT transfers can be received. Current status: " + transfer.getStatus());
        }

        for (StockTransferItem item : transfer.getItems()) {
            Inventory destInv = inventoryRepository
                    .findByTenantIdAndLocationIdAndVariantIdWithLock(tenantId, transfer.getDestinationLocationId(), item.getVariant().getId())
                    .orElseGet(() -> Inventory.builder()
                            .tenantId(tenantId)
                            .locationId(transfer.getDestinationLocationId())
                            .variant(item.getVariant())
                            .quantity(0)
                            .build());

            int before = destInv.getQuantity();
            int after = before + item.getQuantity();
            destInv.setQuantity(after);
            inventoryRepository.save(destInv);

            stockMovementRepository.save(StockMovement.builder()
                    .tenantId(tenantId)
                    .locationId(transfer.getDestinationLocationId())
                    .variant(item.getVariant())
                    .movementType("TRANSFER_IN")
                    .quantity(item.getQuantity())
                    .balanceBefore(before)
                    .balanceAfter(after)
                    .reason("Received transfer " + transfer.getTransferNumber())
                    .referenceNumber(transfer.getTransferNumber())
                    .performedBy(username)
                    .build());
        }

        transfer.setStatus("RECEIVED");
        transfer.setReceivedAt(Instant.now());
        StockTransfer saved = transferRepository.save(transfer);

        reportCacheInvalidator.invalidateAfterCommit(tenantId, CacheDomain.INVENTORY, CacheDomain.TRANSFERS, CacheDomain.SCORE);
        return mapToDto(saved, loadLocationNames(tenantId));
    }

    @Transactional
    public StockTransferDto cancelTransfer(String tenantId, Long transferId, String username) {
        StockTransfer transfer = getTransferOrThrow(tenantId, transferId);
        if ("RECEIVED".equals(transfer.getStatus()) || "CANCELLED".equals(transfer.getStatus())) {
            throw new IllegalStateException("Cannot cancel transfer in status: " + transfer.getStatus());
        }

        if ("IN_TRANSIT".equals(transfer.getStatus())) {
            for (StockTransferItem item : transfer.getItems()) {
                Inventory srcInv = inventoryRepository
                        .findByTenantIdAndLocationIdAndVariantIdWithLock(tenantId, transfer.getSourceLocationId(), item.getVariant().getId())
                        .orElseGet(() -> Inventory.builder()
                                .tenantId(tenantId)
                                .locationId(transfer.getSourceLocationId())
                                .variant(item.getVariant())
                                .quantity(0)
                                .build());

                int before = srcInv.getQuantity();
                int after = before + item.getQuantity();
                srcInv.setQuantity(after);
                inventoryRepository.save(srcInv);

                stockMovementRepository.save(StockMovement.builder()
                        .tenantId(tenantId)
                        .locationId(transfer.getSourceLocationId())
                        .variant(item.getVariant())
                        .movementType("TRANSFER_CANCEL_REVERT")
                        .quantity(item.getQuantity())
                        .balanceBefore(before)
                        .balanceAfter(after)
                        .reason("Cancelled in-transit transfer " + transfer.getTransferNumber())
                        .referenceNumber(transfer.getTransferNumber())
                        .performedBy(username)
                        .build());
            }
        }

        transfer.setStatus("CANCELLED");
        transfer.setCancelledAt(Instant.now());
        StockTransfer saved = transferRepository.save(transfer);

        reportCacheInvalidator.invalidateAfterCommit(tenantId, CacheDomain.INVENTORY, CacheDomain.TRANSFERS, CacheDomain.SCORE);
        return mapToDto(saved, loadLocationNames(tenantId));
    }

    private StockTransfer getTransferOrThrow(String tenantId, Long transferId) {
        return transferRepository.findByIdAndTenantId(transferId, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Stock transfer not found: " + transferId));
    }

    private Map<Long, String> loadLocationNames(String tenantId) {
        Map<Long, String> map = new HashMap<>();
        for (Location loc : locationRepository.findByTenantIdOrderByIsDefaultDescIdAsc(tenantId)) {
            map.put(loc.getId(), loc.getName());
        }
        return map;
    }

    private StockTransferDto mapToDto(StockTransfer t, Map<Long, String> locNames) {
        List<StockTransferItemDto> itemDtos = t.getItems().stream()
                .map(i -> StockTransferItemDto.builder()
                        .id(i.getId())
                        .variantId(i.getVariant().getId())
                        .sku(i.getVariant().getSku())
                        .productName(i.getVariant().getProduct() != null ? i.getVariant().getProduct().getName() : null)
                        .sizeValue(i.getVariant().getSizeValue())
                        .color(i.getVariant().getColor())
                        .quantity(i.getQuantity())
                        .build())
                .toList();

        return StockTransferDto.builder()
                .id(t.getId())
                .transferNumber(t.getTransferNumber())
                .sourceLocationId(t.getSourceLocationId())
                .sourceLocationName(locNames.getOrDefault(t.getSourceLocationId(), "Location #" + t.getSourceLocationId()))
                .destinationLocationId(t.getDestinationLocationId())
                .destinationLocationName(locNames.getOrDefault(t.getDestinationLocationId(), "Location #" + t.getDestinationLocationId()))
                .status(t.getStatus())
                .notes(t.getNotes())
                .createdBy(t.getCreatedBy())
                .dispatchedAt(t.getDispatchedAt())
                .receivedAt(t.getReceivedAt())
                .cancelledAt(t.getCancelledAt())
                .createdAt(t.getCreatedAt())
                .items(itemDtos)
                .build();
    }
}
