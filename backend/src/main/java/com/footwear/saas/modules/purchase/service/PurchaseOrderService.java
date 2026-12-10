package com.footwear.saas.modules.purchase.service;

import com.footwear.saas.common.exception.ResourceNotFoundException;
import com.footwear.saas.modules.catalog.entity.ProductVariant;
import com.footwear.saas.modules.catalog.repository.ProductVariantRepository;
import com.footwear.saas.modules.locations.dto.LocationDtos.LocationDto;
import com.footwear.saas.modules.locations.service.LocationService;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.*;
import com.footwear.saas.modules.purchase.entity.PurchaseOrder;
import com.footwear.saas.modules.purchase.entity.PurchaseOrderItem;
import com.footwear.saas.modules.purchase.entity.Supplier;
import com.footwear.saas.modules.purchase.repository.PurchaseOrderRepository;
import com.footwear.saas.modules.purchase.repository.SupplierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@Service
public class PurchaseOrderService {

    private final PurchaseOrderRepository purchaseOrderRepository;
    private final SupplierRepository supplierRepository;
    private final ProductVariantRepository variantRepository;
    private final LocationService locationService;

    public PurchaseOrderService(
            PurchaseOrderRepository purchaseOrderRepository,
            SupplierRepository supplierRepository,
            ProductVariantRepository variantRepository,
            LocationService locationService
    ) {
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.supplierRepository = supplierRepository;
        this.variantRepository = variantRepository;
        this.locationService = locationService;
    }

    @Transactional(readOnly = true)
    public List<PurchaseOrderDto> listOrders(String tenantId, Long locationId, String status) {
        Long effectiveLocationId = locationService.resolveOptionalLocationForCurrentUser(tenantId, locationId);
        String cleanStatus = status != null && !status.isBlank() ? status.trim().toUpperCase() : null;

        List<PurchaseOrder> orders;
        if (effectiveLocationId != null && cleanStatus != null) {
            orders = purchaseOrderRepository.findByTenantIdAndLocationIdAndStatusOrderByCreatedAtDesc(tenantId, effectiveLocationId, cleanStatus);
        } else if (effectiveLocationId != null) {
            orders = purchaseOrderRepository.findByTenantIdAndLocationIdOrderByCreatedAtDesc(tenantId, effectiveLocationId);
        } else if (cleanStatus != null) {
            orders = purchaseOrderRepository.findByTenantIdAndStatusOrderByCreatedAtDesc(tenantId, cleanStatus);
        } else {
            orders = purchaseOrderRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        }
        return mapOrders(tenantId, orders);
    }

    @Transactional
    public PurchaseOrderDto createOrder(String tenantId, String username, CreatePurchaseOrderRequest request) {
        Long locationId = locationService.resolveLocationId(tenantId, request.getLocationId());
        Supplier supplier = supplierRepository.findByIdAndTenantId(request.getSupplierId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found: " + request.getSupplierId()));
        if (!Boolean.TRUE.equals(supplier.getIsActive())) {
            throw new IllegalStateException("Supplier is inactive: " + supplier.getName());
        }

        String status = "DRAFT";
        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            String requestedStatus = request.getStatus().trim().toUpperCase();
            if (!"DRAFT".equals(requestedStatus) && !"ORDERED".equals(requestedStatus)) {
                throw new IllegalArgumentException("Initial PO status must be DRAFT or ORDERED");
            }
            status = requestedStatus;
        }

        String poNumber = "PO-" + LocalDate.now().toString().replace("-", "") + "-"
                + String.format("%04d", purchaseOrderRepository.countByTenantId(tenantId) + 1)
                + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();

        PurchaseOrder po = PurchaseOrder.builder()
                .tenantId(tenantId)
                .poNumber(poNumber)
                .supplierId(supplier.getId())
                .locationId(locationId)
                .status(status)
                .orderDate(request.getOrderDate() != null ? request.getOrderDate() : LocalDate.now())
                .expectedDate(request.getExpectedDate())
                .notes(request.getNotes())
                .createdBy(username)
                .build();

        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal totalTax = BigDecimal.ZERO;

        for (CreatePurchaseOrderItemRequest itemReq : request.getItems()) {
            ProductVariant variant = variantRepository.findByIdAndTenantId(itemReq.getVariantId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Variant not found: " + itemReq.getVariantId()));

            BigDecimal unitCost = itemReq.getUnitCost() != null ? itemReq.getUnitCost() : BigDecimal.ZERO;
            BigDecimal gstRate = itemReq.getGstRate() != null ? itemReq.getGstRate() : BigDecimal.ZERO;
            BigDecimal qty = BigDecimal.valueOf(itemReq.getOrderedQty());
            BigDecimal lineBase = unitCost.multiply(qty).setScale(2, RoundingMode.HALF_UP);
            BigDecimal lineTax = lineBase.multiply(gstRate).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            BigDecimal lineTotal = lineBase.add(lineTax);

            subtotal = subtotal.add(lineBase);
            totalTax = totalTax.add(lineTax);

            po.getItems().add(PurchaseOrderItem.builder()
                    .tenantId(tenantId)
                    .purchaseOrder(po)
                    .variantId(variant.getId())
                    .orderedQty(itemReq.getOrderedQty())
                    .receivedQty(0)
                    .unitCost(unitCost)
                    .gstRate(gstRate)
                    .lineTotal(lineTotal)
                    .build());
        }

        po.setSubtotalAmount(subtotal);
        po.setTaxAmount(totalTax);
        po.setTotalAmount(subtotal.add(totalTax));

        PurchaseOrder saved = purchaseOrderRepository.save(po);
        return mapOrders(tenantId, List.of(saved)).get(0);
    }

    @Transactional
    public PurchaseOrderDto submitOrder(String tenantId, Long id) {
        PurchaseOrder po = purchaseOrderRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found: " + id));
        locationService.resolveLocationId(tenantId, po.getLocationId());
        if (!"DRAFT".equals(po.getStatus())) {
            throw new IllegalStateException("Only DRAFT purchase orders can be submitted");
        }
        po.setStatus("ORDERED");
        return mapOrders(tenantId, List.of(purchaseOrderRepository.save(po))).get(0);
    }

    @Transactional
    public PurchaseOrderDto cancelOrder(String tenantId, Long id) {
        PurchaseOrder po = purchaseOrderRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found: " + id));
        locationService.resolveLocationId(tenantId, po.getLocationId());
        if ("PARTIALLY_RECEIVED".equals(po.getStatus()) || "RECEIVED".equals(po.getStatus())) {
            throw new IllegalStateException("Cannot cancel a purchase order that already has GRN receipts");
        }
        po.setStatus("CANCELLED");
        return mapOrders(tenantId, List.of(purchaseOrderRepository.save(po))).get(0);
    }

    private List<PurchaseOrderDto> mapOrders(String tenantId, List<PurchaseOrder> orders) {
        if (orders.isEmpty()) return List.of();
        Map<Long, String> supplierNames = new HashMap<>();
        supplierRepository.findByTenantIdOrderByNameAsc(tenantId)
                .forEach(s -> supplierNames.put(s.getId(), s.getName()));
        Map<Long, String> locationNames = new HashMap<>();
        for (LocationDto loc : locationService.listLocations(tenantId)) {
            locationNames.put(loc.getId(), loc.getName());
        }

        Set<Long> variantIds = new HashSet<>();
        orders.forEach(o -> o.getItems().forEach(i -> variantIds.add(i.getVariantId())));
        Map<Long, ProductVariant> variantMap = new HashMap<>();
        if (!variantIds.isEmpty()) {
            variantRepository.findAllById(variantIds).forEach(v -> variantMap.put(v.getId(), v));
        }

        return orders.stream().map(o -> PurchaseOrderDto.builder()
                .id(o.getId())
                .poNumber(o.getPoNumber())
                .supplierId(o.getSupplierId())
                .supplierName(supplierNames.getOrDefault(o.getSupplierId(), "Supplier #" + o.getSupplierId()))
                .locationId(o.getLocationId())
                .locationName(locationNames.getOrDefault(o.getLocationId(), "Location #" + o.getLocationId()))
                .status(o.getStatus())
                .orderDate(o.getOrderDate())
                .expectedDate(o.getExpectedDate())
                .subtotalAmount(o.getSubtotalAmount())
                .taxAmount(o.getTaxAmount())
                .totalAmount(o.getTotalAmount())
                .notes(o.getNotes())
                .createdBy(o.getCreatedBy())
                .createdAt(o.getCreatedAt())
                .items(o.getItems().stream().map(i -> {
                    ProductVariant v = variantMap.get(i.getVariantId());
                    return PurchaseOrderItemDto.builder()
                            .id(i.getId())
                            .variantId(i.getVariantId())
                            .sku(v != null ? v.getSku() : null)
                            .productName(v != null && v.getProduct() != null ? v.getProduct().getName() : null)
                            .sizeValue(v != null ? v.getSizeValue() : null)
                            .color(v != null ? v.getColor() : null)
                            .orderedQty(i.getOrderedQty())
                            .receivedQty(i.getReceivedQty())
                            .unitCost(i.getUnitCost())
                            .gstRate(i.getGstRate())
                            .lineTotal(i.getLineTotal())
                            .build();
                }).toList())
                .build()).toList();
    }
}
