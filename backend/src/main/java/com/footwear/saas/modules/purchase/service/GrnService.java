package com.footwear.saas.modules.purchase.service;

import com.footwear.saas.common.exception.ResourceNotFoundException;
import com.footwear.saas.modules.catalog.entity.ProductVariant;
import com.footwear.saas.modules.catalog.repository.ProductVariantRepository;
import com.footwear.saas.modules.gst.dto.CreatePurchaseGstRequestDto;
import com.footwear.saas.modules.gst.dto.PurchaseGstEntryDto;
import com.footwear.saas.modules.gst.service.PurchaseGstService;
import com.footwear.saas.modules.inventory.dto.StockInRequest;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.inventory.service.InventoryService;
import com.footwear.saas.modules.locations.dto.LocationDtos.LocationDto;
import com.footwear.saas.modules.locations.service.LocationService;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.*;
import com.footwear.saas.modules.purchase.entity.*;
import com.footwear.saas.modules.purchase.repository.GoodsReceiptNoteRepository;
import com.footwear.saas.modules.purchase.repository.PurchaseOrderRepository;
import com.footwear.saas.modules.purchase.repository.SupplierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@Service
public class GrnService {

    private final GoodsReceiptNoteRepository grnRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final SupplierRepository supplierRepository;
    private final ProductVariantRepository variantRepository;
    private final LocationService locationService;
    private final InventoryService inventoryService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private PurchaseGstService purchaseGstService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private InventoryRepository inventoryRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private SupplierPaymentService supplierPaymentService;

    public GrnService(
            GoodsReceiptNoteRepository grnRepository,
            PurchaseOrderRepository purchaseOrderRepository,
            SupplierRepository supplierRepository,
            ProductVariantRepository variantRepository,
            LocationService locationService,
            InventoryService inventoryService
    ) {
        this.grnRepository = grnRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.supplierRepository = supplierRepository;
        this.variantRepository = variantRepository;
        this.locationService = locationService;
        this.inventoryService = inventoryService;
    }

    @Transactional(readOnly = true)
    public List<GrnDto> listGrns(String tenantId, Long locationId) {
        Long effectiveLocationId = locationService.resolveOptionalLocationForCurrentUser(tenantId, locationId);
        List<GoodsReceiptNote> grns = effectiveLocationId != null
                ? grnRepository.findByTenantIdAndLocationIdOrderByCreatedAtDesc(tenantId, effectiveLocationId)
                : grnRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        return mapGrns(tenantId, grns);
    }

    @Transactional
    public GrnDto receiveGrn(String tenantId, String username, ReceiveGrnRequest request) {
        PurchaseOrder po = null;
        Long supplierId;
        Long locationId;

        if (request.getPurchaseOrderId() != null) {
            po = purchaseOrderRepository.findByIdAndTenantId(request.getPurchaseOrderId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found: " + request.getPurchaseOrderId()));
            if (!"ORDERED".equals(po.getStatus()) && !"PARTIALLY_RECEIVED".equals(po.getStatus())) {
                throw new IllegalStateException("Purchase order must be ORDERED or PARTIALLY_RECEIVED to receive GRN (current: " + po.getStatus() + ")");
            }
            Long requestedLoc = request.getLocationId() != null ? request.getLocationId() : po.getLocationId();
            locationId = locationService.resolveLocationId(tenantId, requestedLoc);
            if (!locationId.equals(po.getLocationId())) {
                throw new IllegalArgumentException("GRN location must match Purchase Order location ID: " + po.getLocationId());
            }
            supplierId = po.getSupplierId();
        } else {
            if (request.getSupplierId() == null) {
                throw new IllegalArgumentException("supplierId is required for direct GRN without a Purchase Order");
            }
            Supplier supplier = supplierRepository.findByIdAndTenantId(request.getSupplierId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Supplier not found: " + request.getSupplierId()));
            if (!Boolean.TRUE.equals(supplier.getIsActive())) {
                throw new IllegalStateException("Supplier is inactive: " + supplier.getName());
            }
            supplierId = supplier.getId();
            locationId = locationService.resolveLocationId(tenantId, request.getLocationId());
        }

        String grnNumber = "GRN-" + LocalDate.now().toString().replace("-", "") + "-"
                + String.format("%04d", grnRepository.countByTenantId(tenantId) + 1)
                + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();

        GoodsReceiptNote grn = GoodsReceiptNote.builder()
                .tenantId(tenantId)
                .grnNumber(grnNumber)
                .purchaseOrderId(po != null ? po.getId() : null)
                .supplierId(supplierId)
                .locationId(locationId)
                .supplierInvoiceNumber(request.getSupplierInvoiceNumber())
                .receivedDate(request.getReceivedDate() != null ? request.getReceivedDate() : LocalDate.now())
                .notes(request.getNotes())
                .receivedBy(username)
                .build();

        Map<Long, PurchaseOrderItem> poItemsById = new HashMap<>();
        Map<Long, PurchaseOrderItem> poItemsByVariant = new HashMap<>();
        if (po != null) {
            for (PurchaseOrderItem poi : po.getItems()) {
                poItemsById.put(poi.getId(), poi);
                poItemsByVariant.put(poi.getVariantId(), poi);
            }
        }

        BigDecimal totalAmount = BigDecimal.ZERO;

        for (ReceiveGrnItemRequest itemReq : request.getItems()) {
            variantRepository.findByIdAndTenantId(itemReq.getVariantId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Variant not found: " + itemReq.getVariantId()));

            PurchaseOrderItem poItem = null;
            if (po != null) {
                poItem = itemReq.getPoItemId() != null
                        ? poItemsById.get(itemReq.getPoItemId())
                        : poItemsByVariant.get(itemReq.getVariantId());
                if (poItem == null) {
                    throw new IllegalArgumentException("Variant " + itemReq.getVariantId() + " is not part of Purchase Order " + po.getPoNumber());
                }
                int remaining = poItem.getOrderedQty() - poItem.getReceivedQty();
                if (itemReq.getReceivedQty() > remaining) {
                    throw new IllegalStateException("Over-receipt rejected for variant " + itemReq.getVariantId()
                            + ": remaining=" + remaining + ", attempted=" + itemReq.getReceivedQty());
                }
                poItem.setReceivedQty(poItem.getReceivedQty() + itemReq.getReceivedQty());
            }

            BigDecimal unitCost = itemReq.getUnitCost() != null
                    ? itemReq.getUnitCost()
                    : (poItem != null ? poItem.getUnitCost() : BigDecimal.ZERO);
            BigDecimal lineTotal = unitCost.multiply(BigDecimal.valueOf(itemReq.getReceivedQty()))
                    .setScale(2, RoundingMode.HALF_UP);
            totalAmount = totalAmount.add(lineTotal);

            // Update weighted-average unit cost on ProductVariant before incrementing stock
            if (unitCost.compareTo(BigDecimal.ZERO) > 0) {
                ProductVariant v = variantRepository.findByIdAndTenantId(itemReq.getVariantId(), tenantId).orElse(null);
                if (v != null) {
                    long existingQty = inventoryRepository != null
                            ? Math.max(0L, inventoryRepository.sumTotalStockUnitsForVariant(tenantId, v.getId()))
                            : 0L;
                    BigDecimal oldAvg = v.getAvgUnitCost() != null ? v.getAvgUnitCost() : BigDecimal.ZERO;
                    long newTotalQty = existingQty + itemReq.getReceivedQty();
                    BigDecimal newAvg = newTotalQty > 0
                            ? oldAvg.multiply(BigDecimal.valueOf(existingQty))
                                    .add(unitCost.multiply(BigDecimal.valueOf(itemReq.getReceivedQty())))
                                    .divide(BigDecimal.valueOf(newTotalQty), 2, RoundingMode.HALF_UP)
                            : unitCost;
                    v.setAvgUnitCost(newAvg);
                    variantRepository.save(v);
                }
            }

            grn.getItems().add(GrnItem.builder()
                    .tenantId(tenantId)
                    .grn(grn)
                    .poItemId(poItem != null ? poItem.getId() : null)
                    .variantId(itemReq.getVariantId())
                    .receivedQty(itemReq.getReceivedQty())
                    .unitCost(unitCost)
                    .lineTotal(lineTotal)
                    .build());

            // Increment location inventory & record PURCHASE_GRN stock movement + AFTER_COMMIT cache invalidation
            inventoryService.stockInWithMovementType(
                    StockInRequest.builder()
                            .variantId(itemReq.getVariantId())
                            .locationId(locationId)
                            .quantity(itemReq.getReceivedQty())
                            .reason("Goods Receipt " + grnNumber + (po != null ? " (PO " + po.getPoNumber() + ")" : ""))
                            .referenceNumber(grnNumber)
                            .build(),
                    "PURCHASE_GRN",
                    username
            );
        }

        grn.setTotalAmount(totalAmount);
        GoodsReceiptNote savedGrn = grnRepository.save(grn);

        if (supplierPaymentService != null && totalAmount.compareTo(BigDecimal.ZERO) > 0) {
            supplierPaymentService.recordGrnBillEntry(
                    tenantId, supplierId, savedGrn.getId(), savedGrn.getGrnNumber(), totalAmount, username);
        }

        if (po != null) {
            boolean allReceived = po.getItems().stream()
                    .allMatch(i -> i.getReceivedQty() >= i.getOrderedQty());
            po.setStatus(allReceived ? "RECEIVED" : "PARTIALLY_RECEIVED");
            purchaseOrderRepository.save(po);
        }

        Long gstItcEntryId = createDraftGstItcIfRequested(tenantId, username, request, savedGrn, supplierId, poItemsById);
        GrnDto dto = mapGrns(tenantId, List.of(savedGrn)).get(0);
        dto.setGstItcEntryId(gstItcEntryId);
        return dto;
    }

    private Long createDraftGstItcIfRequested(
            String tenantId,
            String username,
            ReceiveGrnRequest request,
            GoodsReceiptNote savedGrn,
            Long supplierId,
            Map<Long, PurchaseOrderItem> poItemsById
    ) {
        if (!Boolean.TRUE.equals(request.getCreateDraftGstItc())
                || purchaseGstService == null
                || savedGrn.getSupplierInvoiceNumber() == null
                || savedGrn.getSupplierInvoiceNumber().isBlank()) {
            return null;
        }
        Supplier supplier = supplierRepository.findByIdAndTenantId(supplierId, tenantId).orElse(null);
        String supplierName = supplier != null ? supplier.getName() : "Supplier #" + supplierId;
        String supplierGstin = supplier != null && supplier.getGstin() != null && !supplier.getGstin().isBlank()
                ? supplier.getGstin() : "URD";

        List<CreatePurchaseGstRequestDto.PurchaseItemRequest> gstItems = new ArrayList<>();
        for (GrnItem item : savedGrn.getItems()) {
            PurchaseOrderItem poItem = item.getPoItemId() != null ? poItemsById.get(item.getPoItemId()) : null;
            BigDecimal gstRate = poItem != null && poItem.getGstRate() != null ? poItem.getGstRate() : BigDecimal.ZERO;
            CreatePurchaseGstRequestDto.PurchaseItemRequest reqItem = new CreatePurchaseGstRequestDto.PurchaseItemRequest();
            reqItem.setItemDescription("GRN " + savedGrn.getGrnNumber() + " Variant #" + item.getVariantId());
            reqItem.setHsnCode("6403");
            reqItem.setQuantity(item.getReceivedQty());
            reqItem.setUnitPrice(item.getUnitCost());
            reqItem.setTaxableAmount(item.getLineTotal());
            reqItem.setGstRate(gstRate);
            gstItems.add(reqItem);
        }

        CreatePurchaseGstRequestDto gstReq = new CreatePurchaseGstRequestDto();
        gstReq.setSupplierName(supplierName);
        gstReq.setSupplierGstin(supplierGstin);
        gstReq.setSupplierAddress(supplier != null ? supplier.getAddress() : null);
        gstReq.setSupplierInvoiceNumber(savedGrn.getSupplierInvoiceNumber());
        gstReq.setInvoiceDate(savedGrn.getReceivedDate());
        gstReq.setItems(gstItems);

        PurchaseGstEntryDto created = purchaseGstService.createPurchaseEntry(tenantId, gstReq, username);
        return created != null ? created.getPurchaseEntryId() : null;
    }

    private List<GrnDto> mapGrns(String tenantId, List<GoodsReceiptNote> grns) {
        if (grns.isEmpty()) return List.of();
        Map<Long, String> supplierNames = new HashMap<>();
        supplierRepository.findByTenantIdOrderByNameAsc(tenantId)
                .forEach(s -> supplierNames.put(s.getId(), s.getName()));
        Map<Long, String> locationNames = new HashMap<>();
        for (LocationDto loc : locationService.listLocations(tenantId)) {
            locationNames.put(loc.getId(), loc.getName());
        }
        Map<Long, String> poNumbers = new HashMap<>();
        purchaseOrderRepository.findByTenantIdOrderByCreatedAtDesc(tenantId)
                .forEach(p -> poNumbers.put(p.getId(), p.getPoNumber()));

        Set<Long> variantIds = new HashSet<>();
        grns.forEach(g -> g.getItems().forEach(i -> variantIds.add(i.getVariantId())));
        Map<Long, ProductVariant> variantMap = new HashMap<>();
        if (!variantIds.isEmpty()) {
            variantRepository.findAllById(variantIds).forEach(v -> variantMap.put(v.getId(), v));
        }

        return grns.stream().map(g -> GrnDto.builder()
                .id(g.getId())
                .grnNumber(g.getGrnNumber())
                .purchaseOrderId(g.getPurchaseOrderId())
                .poNumber(g.getPurchaseOrderId() != null ? poNumbers.get(g.getPurchaseOrderId()) : null)
                .supplierId(g.getSupplierId())
                .supplierName(supplierNames.getOrDefault(g.getSupplierId(), "Supplier #" + g.getSupplierId()))
                .locationId(g.getLocationId())
                .locationName(locationNames.getOrDefault(g.getLocationId(), "Location #" + g.getLocationId()))
                .supplierInvoiceNumber(g.getSupplierInvoiceNumber())
                .receivedDate(g.getReceivedDate())
                .totalAmount(g.getTotalAmount())
                .notes(g.getNotes())
                .receivedBy(g.getReceivedBy())
                .createdAt(g.getCreatedAt())
                .items(g.getItems().stream().map(i -> {
                    ProductVariant v = variantMap.get(i.getVariantId());
                    return GrnItemDto.builder()
                            .id(i.getId())
                            .poItemId(i.getPoItemId())
                            .variantId(i.getVariantId())
                            .sku(v != null ? v.getSku() : null)
                            .productName(v != null && v.getProduct() != null ? v.getProduct().getName() : null)
                            .receivedQty(i.getReceivedQty())
                            .unitCost(i.getUnitCost())
                            .lineTotal(i.getLineTotal())
                            .build();
                }).toList())
                .build()).toList();
    }
}
