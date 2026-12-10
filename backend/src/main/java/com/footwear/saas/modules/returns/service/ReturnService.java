package com.footwear.saas.modules.returns.service;

import com.footwear.saas.common.exception.ResourceNotFoundException;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.service.AuditLogService;
import com.footwear.saas.modules.catalog.entity.ProductVariant;
import com.footwear.saas.modules.catalog.repository.ProductVariantRepository;
import com.footwear.saas.modules.inventory.entity.Inventory;
import com.footwear.saas.modules.inventory.entity.StockMovement;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.inventory.repository.StockMovementRepository;
import com.footwear.saas.modules.pos.entity.Sale;
import com.footwear.saas.modules.pos.entity.SaleItem;
import com.footwear.saas.modules.pos.repository.SaleItemRepository;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.returns.dto.*;
import com.footwear.saas.modules.returns.entity.ExchangeItem;
import com.footwear.saas.modules.returns.entity.ProductReturn;
import com.footwear.saas.modules.returns.entity.ReturnItem;
import com.footwear.saas.modules.returns.entity.ReturnSequence;
import com.footwear.saas.modules.returns.repository.ExchangeItemRepository;
import com.footwear.saas.modules.returns.repository.ProductReturnRepository;
import com.footwear.saas.modules.returns.repository.ReturnItemRepository;
import com.footwear.saas.modules.returns.repository.ReturnSequenceRepository;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.entity.TenantSettings;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.modules.tenant.repository.TenantSettingsRepository;
import com.footwear.saas.multitenancy.TenantContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class ReturnService {

    private final ProductReturnRepository productReturnRepository;
    private final ReturnItemRepository returnItemRepository;
    private final ExchangeItemRepository exchangeItemRepository;
    private final ReturnSequenceRepository returnSequenceRepository;
    private final SaleRepository saleRepository;
    private final SaleItemRepository saleItemRepository;
    private final InventoryRepository inventoryRepository;
    private final StockMovementRepository stockMovementRepository;
    private final ProductVariantRepository productVariantRepository;
    private final UserRepository userRepository;
    private final TenantRepository tenantRepository;
    private final TenantSettingsRepository tenantSettingsRepository;
    private final AuditLogService auditLogService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.footwear.saas.modules.reports.cache.ReportCacheInvalidator reportCacheInvalidator;

    @org.springframework.beans.factory.annotation.Autowired
    private com.footwear.saas.modules.locations.service.LocationService locationService;

    public ReturnService(
            ProductReturnRepository productReturnRepository,
            ReturnItemRepository returnItemRepository,
            ExchangeItemRepository exchangeItemRepository,
            ReturnSequenceRepository returnSequenceRepository,
            SaleRepository saleRepository,
            SaleItemRepository saleItemRepository,
            InventoryRepository inventoryRepository,
            StockMovementRepository stockMovementRepository,
            ProductVariantRepository productVariantRepository,
            UserRepository userRepository,
            TenantRepository tenantRepository,
            TenantSettingsRepository tenantSettingsRepository,
            AuditLogService auditLogService
    ) {
        this.productReturnRepository = productReturnRepository;
        this.returnItemRepository = returnItemRepository;
        this.exchangeItemRepository = exchangeItemRepository;
        this.returnSequenceRepository = returnSequenceRepository;
        this.saleRepository = saleRepository;
        this.saleItemRepository = saleItemRepository;
        this.inventoryRepository = inventoryRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.productVariantRepository = productVariantRepository;
        this.userRepository = userRepository;
        this.tenantRepository = tenantRepository;
        this.tenantSettingsRepository = tenantSettingsRepository;
        this.auditLogService = auditLogService;
    }

    /**
     * Check return/exchange eligibility for an original sale by invoice number or ID.
     */
    @Transactional(readOnly = true)
    public ReturnEligibilityDto checkEligibility(Long saleId) {
        String tenantId = requireTenantId();

        Sale sale = saleRepository.findByIdAndTenantId(saleId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Sale not found with ID: " + saleId));

        List<EligibleItemDto> eligibleItems = new ArrayList<>();
        boolean hasEligibleItems = false;

        for (SaleItem item : sale.getItems()) {
            Integer alreadyReturned = returnItemRepository.sumReturnedQuantityBySaleItemId(tenantId, item.getId());
            if (alreadyReturned == null) alreadyReturned = 0;
            int remaining = Math.max(0, item.getQuantity() - alreadyReturned);

            if (remaining > 0) {
                hasEligibleItems = true;
            }

            BigDecimal netUnitPrice = item.getItemTotal()
                    .divide(BigDecimal.valueOf(item.getQuantity()), 2, RoundingMode.HALF_UP);

            eligibleItems.add(EligibleItemDto.builder()
                    .saleItemId(item.getId())
                    .variantId(item.getVariant().getId())
                    .productName(item.getProductName())
                    .articleNumber(item.getArticleNumber())
                    .brandName(item.getBrandName())
                    .sizeSystem(item.getSizeSystem())
                    .sizeValue(item.getSizeValue())
                    .color(item.getColor())
                    .sku(item.getSku())
                    .purchasedQuantity(item.getQuantity())
                    .alreadyReturnedQuantity(alreadyReturned)
                    .remainingReturnableQuantity(remaining)
                    .netUnitPrice(netUnitPrice)
                    .mrp(item.getMrp())
                    .build());
        }

        return ReturnEligibilityDto.builder()
                .saleId(sale.getId())
                .saleNumber(sale.getSaleNumber())
                .saleDate(sale.getCreatedAt())
                .customerName(sale.getCustomerName())
                .customerPhone(sale.getCustomerPhone())
                .grandTotal(sale.getGrandTotal())
                .eligibleForReturn(hasEligibleItems)
                .policyNotes(hasEligibleItems
                        ? "Items eligible for return or shoe size exchange within valid return window."
                        : "All purchased items on this invoice have already been fully returned or exchanged.")
                .items(eligibleItems)
                .build();
    }

    /**
     * Process a pure Product Return (refund to customer, condition evaluation, selective restock).
     */
    public ReturnResponseDto processReturn(ProcessReturnRequest request, Long processedByUserId, String username) {
        String tenantId = requireTenantId();

        // 1. Idempotency Check
        if (StringUtils.hasText(request.getIdempotencyKey())) {
            Optional<ProductReturn> existing = productReturnRepository.findByTenantIdAndIdempotencyKey(tenantId, request.getIdempotencyKey().trim());
            if (existing.isPresent()) {
                return mapToDto(existing.get());
            }
        }

        // 2. Validate User & Payment Method
        User processedBy = userRepository.findByIdAndTenantId(processedByUserId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff user not found: " + processedByUserId));

        String refundMethod = request.getRefundPaymentMethod().trim().toUpperCase();
        if (!"CASH".equals(refundMethod) && !"UPI".equals(refundMethod)) {
            throw new IllegalArgumentException("Unsupported refund method: '" + refundMethod + "'. Only CASH and UPI are supported.");
        }

        // 3. Find Sale & Validate Tenant
        Sale sale = saleRepository.findByIdAndTenantId(request.getSaleId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Original sale not found: " + request.getSaleId()));

        // 4. Generate Return Number atomically
        String returnNumber = generateSequenceNumber(tenantId, "RET");

        String processedByName = processedBy.getFirstName() != null
                ? (processedBy.getFirstName() + (processedBy.getLastName() != null ? " " + processedBy.getLastName() : ""))
                : processedBy.getUsername();

        // 5. Process Return Items
        BigDecimal totalReturnAmount = BigDecimal.ZERO;
        List<ReturnItem> returnItems = new ArrayList<>();

        Long processedLocationId = locationService.resolveLocationId(
                tenantId,
                request.getProcessedLocationId() != null ? request.getProcessedLocationId() : sale.getLocationId()
        );

        ProductReturn productReturn = ProductReturn.builder()
                .tenantId(tenantId)
                .processedLocationId(processedLocationId)
                .returnNumber(returnNumber)
                .returnType("RETURN")
                .sale(sale)
                .originalSaleNumber(sale.getSaleNumber())
                .processedBy(processedBy)
                .processedByName(processedByName)
                .customerName(sale.getCustomerName())
                .customerPhone(sale.getCustomerPhone())
                .refundPaymentMethod(refundMethod)
                .refundPaymentReference(request.getRefundPaymentReference())
                .reason(request.getReason())
                .notes(request.getNotes())
                .idempotencyKey(StringUtils.hasText(request.getIdempotencyKey()) ? request.getIdempotencyKey().trim() : null)
                .build();

        for (ReturnItemRequest itemReq : request.getItems()) {
            SaleItem saleItem = saleItemRepository.findByIdAndTenantId(itemReq.getSaleItemId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Sale item not found: " + itemReq.getSaleItemId()));

            if (!saleItem.getSale().getId().equals(sale.getId())) {
                throw new IllegalArgumentException("Sale item does not belong to the referenced invoice.");
            }

            // Check duplicate/excess return validation
            Integer alreadyReturned = returnItemRepository.sumReturnedQuantityBySaleItemId(tenantId, saleItem.getId());
            if (alreadyReturned == null) alreadyReturned = 0;
            int remaining = saleItem.getQuantity() - alreadyReturned;

            if (itemReq.getQuantity() > remaining) {
                throw new IllegalArgumentException("Cannot return " + itemReq.getQuantity() + " units of "
                        + saleItem.getProductName() + ". Only " + remaining + " units remain eligible for return.");
            }

            BigDecimal unitPrice = saleItem.getItemTotal()
                    .divide(BigDecimal.valueOf(saleItem.getQuantity()), 2, RoundingMode.HALF_UP);
            BigDecimal itemRefund = unitPrice.multiply(BigDecimal.valueOf(itemReq.getQuantity()));
            totalReturnAmount = totalReturnAmount.add(itemRefund);

            String condition = itemReq.getItemCondition().trim().toUpperCase();
            if (!"RESALABLE".equals(condition) && !"DAMAGED".equals(condition) && !"DEFECTIVE".equals(condition)) {
                throw new IllegalArgumentException("Invalid product condition: '" + condition + "'. Must be RESALABLE, DAMAGED, or DEFECTIVE.");
            }

            boolean restocked = false;
            ProductVariant variant = saleItem.getVariant();

            if ("RESALABLE".equals(condition)) {
                // Restore stock to sellable inventory at processing location with pessimistic locking
                Inventory inventory = inventoryRepository.findByTenantIdAndLocationIdAndVariantIdWithLock(tenantId, processedLocationId, variant.getId())
                        .orElseGet(() -> Inventory.builder()
                                .tenantId(tenantId)
                                .locationId(processedLocationId)
                                .variant(variant)
                                .quantity(0)
                                .build());

                int prevQty = inventory.getQuantity();
                int newQty = prevQty + itemReq.getQuantity();
                inventory.setQuantity(newQty);
                inventoryRepository.save(inventory);

                // Stock Movement Record
                StockMovement movement = StockMovement.builder()
                        .tenantId(tenantId)
                        .locationId(processedLocationId)
                        .variant(variant)
                        .movementType("RETURN_RESTOCK")
                        .quantity(itemReq.getQuantity())
                        .balanceBefore(prevQty)
                        .balanceAfter(newQty)
                        .reason("Customer Return - " + returnNumber + ": " + request.getReason())
                        .referenceNumber(returnNumber)
                        .performedBy(username)
                        .build();
                stockMovementRepository.save(movement);
                restocked = true;
            } else {
                // Damaged or Defective: Do NOT restore sellable inventory. Record audit movement.
                Inventory inventory = inventoryRepository.findByTenantIdAndLocationIdAndVariantId(tenantId, processedLocationId, variant.getId()).orElse(null);
                int currentQty = inventory != null ? inventory.getQuantity() : 0;

                StockMovement movement = StockMovement.builder()
                        .tenantId(tenantId)
                        .locationId(processedLocationId)
                        .variant(variant)
                        .movementType("RETURN_DAMAGED")
                        .quantity(itemReq.getQuantity())
                        .balanceBefore(currentQty)
                        .balanceAfter(currentQty) // balance unchanged
                        .reason("Damaged/Defective Return - " + returnNumber + " (" + condition + "): "
                                + (StringUtils.hasText(itemReq.getConditionNotes()) ? itemReq.getConditionNotes() : request.getReason()))
                        .referenceNumber(returnNumber)
                        .performedBy(username)
                        .build();
                stockMovementRepository.save(movement);
                restocked = false;
            }

            ReturnItem returnItem = ReturnItem.builder()
                    .productReturn(productReturn)
                    .tenantId(tenantId)
                    .saleItem(saleItem)
                    .returnedVariant(variant)
                    .productName(saleItem.getProductName())
                    .articleNumber(saleItem.getArticleNumber())
                    .brandName(saleItem.getBrandName())
                    .sizeSystem(saleItem.getSizeSystem())
                    .sizeValue(saleItem.getSizeValue())
                    .color(saleItem.getColor())
                    .sku(saleItem.getSku())
                    .quantity(itemReq.getQuantity())
                    .unitPrice(unitPrice)
                    .totalRefundAmount(itemRefund)
                    .itemCondition(condition)
                    .restocked(restocked)
                    .conditionNotes(itemReq.getConditionNotes())
                    .build();

            returnItems.add(returnItem);
        }

        productReturn.setTotalReturnAmount(totalReturnAmount);
        productReturn.setNetRefundAmount(totalReturnAmount);
        productReturn.setReturnItems(returnItems);

        ProductReturn savedReturn = productReturnRepository.save(productReturn);

        // Audit Log
        auditLogService.logEvent(
                tenantId,
                processedByUserId,
                username,
                "RETURN_PROCESSED",
                "Processed return " + returnNumber + " for original sale " + sale.getSaleNumber()
                        + " with refund amount " + totalReturnAmount + " via " + refundMethod,
                null
        );

        if (reportCacheInvalidator != null) {
            reportCacheInvalidator.invalidateAfterCommit(
                    tenantId,
                    com.footwear.saas.modules.reports.cache.CacheDomain.RETURNS,
                    com.footwear.saas.modules.reports.cache.CacheDomain.SALES,
                    com.footwear.saas.modules.reports.cache.CacheDomain.INVENTORY,
                    com.footwear.saas.modules.reports.cache.CacheDomain.GST,
                    com.footwear.saas.modules.reports.cache.CacheDomain.SCORE
            );
        }

        return mapToDto(savedReturn);
    }

    /**
     * Process Shoe Size / Variant Exchange (returned item selective restock + replacement item inventory deduction + net price difference).
     */
    public ReturnResponseDto processExchange(ProcessExchangeRequest request, Long processedByUserId, String username) {
        String tenantId = requireTenantId();

        // 1. Idempotency Check
        if (StringUtils.hasText(request.getIdempotencyKey())) {
            Optional<ProductReturn> existing = productReturnRepository.findByTenantIdAndIdempotencyKey(tenantId, request.getIdempotencyKey().trim());
            if (existing.isPresent()) {
                return mapToDto(existing.get());
            }
        }

        // 2. Validate User
        User processedBy = userRepository.findByIdAndTenantId(processedByUserId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff user not found: " + processedByUserId));

        // 3. Find Sale & Validate Tenant
        Sale sale = saleRepository.findByIdAndTenantId(request.getSaleId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Original sale not found: " + request.getSaleId()));

        // 4. Generate Exchange Number atomically
        String exchangeNumber = generateSequenceNumber(tenantId, "EXC");

        String processedByName = processedBy.getFirstName() != null
                ? (processedBy.getFirstName() + (processedBy.getLastName() != null ? " " + processedBy.getLastName() : ""))
                : processedBy.getUsername();

        Long processedLocationId = locationService.resolveLocationId(
                tenantId,
                request.getProcessedLocationId() != null ? request.getProcessedLocationId() : sale.getLocationId()
        );

        ProductReturn productReturn = ProductReturn.builder()
                .tenantId(tenantId)
                .processedLocationId(processedLocationId)
                .returnNumber(exchangeNumber)
                .returnType("EXCHANGE")
                .sale(sale)
                .originalSaleNumber(sale.getSaleNumber())
                .processedBy(processedBy)
                .processedByName(processedByName)
                .customerName(sale.getCustomerName())
                .customerPhone(sale.getCustomerPhone())
                .reason(request.getReason())
                .notes(request.getNotes())
                .idempotencyKey(StringUtils.hasText(request.getIdempotencyKey()) ? request.getIdempotencyKey().trim() : null)
                .build();

        // 5. Step A: Process Returned Items
        BigDecimal totalReturnAmount = BigDecimal.ZERO;
        List<ReturnItem> returnItems = new ArrayList<>();

        for (ReturnItemRequest itemReq : request.getReturnItems()) {
            SaleItem saleItem = saleItemRepository.findByIdAndTenantId(itemReq.getSaleItemId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Sale item not found: " + itemReq.getSaleItemId()));

            if (!saleItem.getSale().getId().equals(sale.getId())) {
                throw new IllegalArgumentException("Sale item does not belong to the referenced invoice.");
            }

            Integer alreadyReturned = returnItemRepository.sumReturnedQuantityBySaleItemId(tenantId, saleItem.getId());
            if (alreadyReturned == null) alreadyReturned = 0;
            int remaining = saleItem.getQuantity() - alreadyReturned;

            if (itemReq.getQuantity() > remaining) {
                throw new IllegalArgumentException("Cannot exchange " + itemReq.getQuantity() + " units of "
                        + saleItem.getProductName() + ". Only " + remaining + " units remain eligible.");
            }

            BigDecimal unitPrice = saleItem.getItemTotal()
                    .divide(BigDecimal.valueOf(saleItem.getQuantity()), 2, RoundingMode.HALF_UP);
            BigDecimal itemRefund = unitPrice.multiply(BigDecimal.valueOf(itemReq.getQuantity()));
            totalReturnAmount = totalReturnAmount.add(itemRefund);

            String condition = itemReq.getItemCondition().trim().toUpperCase();
            if (!"RESALABLE".equals(condition) && !"DAMAGED".equals(condition) && !"DEFECTIVE".equals(condition)) {
                throw new IllegalArgumentException("Invalid product condition: '" + condition + "'. Must be RESALABLE, DAMAGED, or DEFECTIVE.");
            }

            boolean restocked = false;
            ProductVariant variant = saleItem.getVariant();

            if ("RESALABLE".equals(condition)) {
                Inventory inventory = inventoryRepository.findByTenantIdAndLocationIdAndVariantIdWithLock(tenantId, processedLocationId, variant.getId())
                        .orElseGet(() -> Inventory.builder()
                                .tenantId(tenantId)
                                .locationId(processedLocationId)
                                .variant(variant)
                                .quantity(0)
                                .build());

                int prevQty = inventory.getQuantity();
                int newQty = prevQty + itemReq.getQuantity();
                inventory.setQuantity(newQty);
                inventoryRepository.save(inventory);

                StockMovement movement = StockMovement.builder()
                        .tenantId(tenantId)
                        .locationId(processedLocationId)
                        .variant(variant)
                        .movementType("RETURN_RESTOCK")
                        .quantity(itemReq.getQuantity())
                        .balanceBefore(prevQty)
                        .balanceAfter(newQty)
                        .reason("Exchange Inflow - " + exchangeNumber + ": " + request.getReason())
                        .referenceNumber(exchangeNumber)
                        .performedBy(username)
                        .build();
                stockMovementRepository.save(movement);
                restocked = true;
            } else {
                Inventory inventory = inventoryRepository.findByTenantIdAndLocationIdAndVariantId(tenantId, processedLocationId, variant.getId()).orElse(null);
                int currentQty = inventory != null ? inventory.getQuantity() : 0;

                StockMovement movement = StockMovement.builder()
                        .tenantId(tenantId)
                        .locationId(processedLocationId)
                        .variant(variant)
                        .movementType("RETURN_DAMAGED")
                        .quantity(itemReq.getQuantity())
                        .balanceBefore(currentQty)
                        .balanceAfter(currentQty)
                        .reason("Damaged Exchange Inflow - " + exchangeNumber + " (" + condition + "): "
                                + (StringUtils.hasText(itemReq.getConditionNotes()) ? itemReq.getConditionNotes() : request.getReason()))
                        .referenceNumber(exchangeNumber)
                        .performedBy(username)
                        .build();
                stockMovementRepository.save(movement);
                restocked = false;
            }

            ReturnItem returnItem = ReturnItem.builder()
                    .productReturn(productReturn)
                    .tenantId(tenantId)
                    .saleItem(saleItem)
                    .returnedVariant(variant)
                    .productName(saleItem.getProductName())
                    .articleNumber(saleItem.getArticleNumber())
                    .brandName(saleItem.getBrandName())
                    .sizeSystem(saleItem.getSizeSystem())
                    .sizeValue(saleItem.getSizeValue())
                    .color(saleItem.getColor())
                    .sku(saleItem.getSku())
                    .quantity(itemReq.getQuantity())
                    .unitPrice(unitPrice)
                    .totalRefundAmount(itemRefund)
                    .itemCondition(condition)
                    .restocked(restocked)
                    .conditionNotes(itemReq.getConditionNotes())
                    .build();

            returnItems.add(returnItem);
        }

        // 6. Step B: Process Replacement Items (Deduct Inventory & Atomic Checks)
        BigDecimal replacementTotalAmount = BigDecimal.ZERO;
        List<ExchangeItem> exchangeItems = new ArrayList<>();

        for (ExchangeReplacementRequest replReq : request.getReplacementItems()) {
            ProductVariant replVariant = productVariantRepository.findByIdAndTenantIdWithDetails(replReq.getVariantId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Replacement product variant not found: " + replReq.getVariantId()));

            // Pessimistic write lock on inventory row at processing location
            Inventory inventory = inventoryRepository.findByTenantIdAndLocationIdAndVariantIdWithLock(tenantId, processedLocationId, replVariant.getId())
                    .orElseThrow(() -> new IllegalStateException("No inventory record found for replacement SKU: " + replVariant.getSku()));

            if (inventory.getQuantity() < replReq.getQuantity()) {
                throw new IllegalStateException("Insufficient replacement stock for " + replVariant.getProduct().getName()
                        + " (Size: " + replVariant.getSizeValue() + ", Color: " + replVariant.getColor()
                        + ", SKU: " + replVariant.getSku() + "). Available: " + inventory.getQuantity()
                        + ", Requested: " + replReq.getQuantity());
            }

            int prevQty = inventory.getQuantity();
            int newQty = prevQty - replReq.getQuantity();
            inventory.setQuantity(newQty);
            inventoryRepository.save(inventory);

            // Record stock movement for replacement outgoing
            StockMovement movement = StockMovement.builder()
                    .tenantId(tenantId)
                    .locationId(processedLocationId)
                    .variant(replVariant)
                    .movementType("EXCHANGE_OUT")
                    .quantity(-replReq.getQuantity())
                    .balanceBefore(prevQty)
                    .balanceAfter(newQty)
                    .reason("Exchange Outflow - " + exchangeNumber + ": " + request.getReason())
                    .referenceNumber(exchangeNumber)
                    .performedBy(username)
                    .build();
            stockMovementRepository.save(movement);

            BigDecimal unitPrice = replVariant.getSellingPrice();
            BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(replReq.getQuantity()));
            replacementTotalAmount = replacementTotalAmount.add(lineTotal);

            ExchangeItem exchangeItem = ExchangeItem.builder()
                    .productReturn(productReturn)
                    .tenantId(tenantId)
                    .replacementVariant(replVariant)
                    .productName(replVariant.getProduct().getName())
                    .articleNumber(replVariant.getProduct().getArticleNumber())
                    .brandName(replVariant.getProduct().getBrand() != null ? replVariant.getProduct().getBrand().getName() : "")
                    .sizeSystem(replVariant.getSizeSystem().getCode())
                    .sizeValue(replVariant.getSizeValue())
                    .color(replVariant.getColor())
                    .sku(replVariant.getSku())
                    .quantity(replReq.getQuantity())
                    .unitPrice(unitPrice)
                    .totalPrice(lineTotal)
                    .build();

            exchangeItems.add(exchangeItem);
        }

        // 7. Step C: Financial Price Adjustment
        BigDecimal priceDifference = replacementTotalAmount.subtract(totalReturnAmount);

        if (priceDifference.compareTo(BigDecimal.ZERO) > 0) {
            // Replacement is more expensive: Customer pays difference
            String addMethod = request.getAdditionalPaymentMethod() != null ? request.getAdditionalPaymentMethod().trim().toUpperCase() : "";
            if (!"CASH".equals(addMethod) && !"UPI".equals(addMethod)) {
                throw new IllegalArgumentException("Replacement price exceeds returned item credit by " + priceDifference
                        + ". Additional payment method must be CASH or UPI.");
            }
            productReturn.setAdditionalPaymentAmount(priceDifference);
            productReturn.setAdditionalPaymentMethod(addMethod);
            productReturn.setAdditionalPaymentReference(request.getAdditionalPaymentReference());
            productReturn.setNetRefundAmount(BigDecimal.ZERO);
            productReturn.setRefundPaymentMethod("NONE");
        } else if (priceDifference.compareTo(BigDecimal.ZERO) < 0) {
            // Replacement is cheaper: Customer receives refund of difference
            BigDecimal refundDiff = priceDifference.abs();
            String refMethod = request.getRefundPaymentMethod() != null ? request.getRefundPaymentMethod().trim().toUpperCase() : "";
            if (!"CASH".equals(refMethod) && !"UPI".equals(refMethod)) {
                throw new IllegalArgumentException("Returned item credit exceeds replacement by " + refundDiff
                        + ". Refund payment method must be CASH or UPI.");
            }
            productReturn.setNetRefundAmount(refundDiff);
            productReturn.setRefundPaymentMethod(refMethod);
            productReturn.setRefundPaymentReference(request.getRefundPaymentReference());
            productReturn.setAdditionalPaymentAmount(BigDecimal.ZERO);
            productReturn.setAdditionalPaymentMethod("NONE");
        } else {
            // Even exchange
            productReturn.setNetRefundAmount(BigDecimal.ZERO);
            productReturn.setAdditionalPaymentAmount(BigDecimal.ZERO);
            productReturn.setRefundPaymentMethod("NONE");
            productReturn.setAdditionalPaymentMethod("NONE");
        }

        productReturn.setTotalReturnAmount(totalReturnAmount);
        productReturn.setReplacementTotalAmount(replacementTotalAmount);
        productReturn.setReturnItems(returnItems);
        productReturn.setExchangeItems(exchangeItems);

        ProductReturn savedExchange = productReturnRepository.save(productReturn);

        // Audit Log
        auditLogService.logEvent(
                tenantId,
                processedByUserId,
                username,
                "EXCHANGE_PROCESSED",
                "Processed shoe size exchange " + exchangeNumber + " for original sale " + sale.getSaleNumber()
                        + ". Net adjustment: " + priceDifference,
                null
        );

        if (reportCacheInvalidator != null) {
            reportCacheInvalidator.invalidateAfterCommit(
                    tenantId,
                    com.footwear.saas.modules.reports.cache.CacheDomain.RETURNS,
                    com.footwear.saas.modules.reports.cache.CacheDomain.SALES,
                    com.footwear.saas.modules.reports.cache.CacheDomain.INVENTORY,
                    com.footwear.saas.modules.reports.cache.CacheDomain.GST,
                    com.footwear.saas.modules.reports.cache.CacheDomain.SCORE
            );
        }

        return mapToDto(savedExchange);
    }

    /**
     * Get paginated returns and exchanges history.
     */
    @Transactional(readOnly = true)
    public Page<ReturnResponseDto> getReturns(String query, Pageable pageable) {
        String tenantId = requireTenantId();
        if (StringUtils.hasText(query)) {
            return productReturnRepository.searchReturns(tenantId, query.trim(), pageable).map(this::mapToDto);
        }
        return productReturnRepository.findAllByTenantId(tenantId, pageable).map(this::mapToDto);
    }

    /**
     * Get single return/exchange by ID.
     */
    @Transactional(readOnly = true)
    public ReturnResponseDto getReturnById(Long returnId) {
        String tenantId = requireTenantId();
        ProductReturn productReturn = productReturnRepository.findByIdAndTenantId(returnId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Return not found: " + returnId));
        return mapToDto(productReturn);
    }

    /**
     * Get detailed Return Receipt DTO for printing.
     */
    @Transactional(readOnly = true)
    public ReturnReceiptDto getReturnReceipt(Long returnId) {
        String tenantId = requireTenantId();
        ProductReturn r = productReturnRepository.findByIdAndTenantId(returnId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Return not found: " + returnId));

        Tenant tenant = tenantRepository.findById(tenantId).orElse(null);
        TenantSettings settings = tenantSettingsRepository.findById(tenantId).orElse(null);

        String storeName = tenant != null ? tenant.getName() : "Footwear Shop";
        String storeAddress = tenant != null ? tenant.getAddress() : "";
        String storePhone = tenant != null ? tenant.getPhone() : "";
        String storeEmail = tenant != null ? tenant.getEmail() : "";
        String taxNumber = tenant != null ? tenant.getTaxNumber() : "";
        String currency = tenant != null ? tenant.getCurrency() : "INR";
        String footerMsg = settings != null && settings.getReceiptFooterMessage() != null
                ? settings.getReceiptFooterMessage()
                : "Thank you for shopping with us! Visit again!";

        ReturnResponseDto dto = mapToDto(r);

        return ReturnReceiptDto.builder()
                .storeName(storeName)
                .storeAddress(storeAddress)
                .storePhone(storePhone)
                .storeEmail(storeEmail)
                .taxNumber(taxNumber)
                .currency(currency)
                .returnNumber(r.getReturnNumber())
                .returnType(r.getReturnType())
                .originalSaleNumber(r.getOriginalSaleNumber())
                .createdAt(r.getCreatedAt())
                .processedByName(r.getProcessedByName())
                .customerName(r.getCustomerName())
                .customerPhone(r.getCustomerPhone())
                .reason(r.getReason())
                .totalReturnAmount(r.getTotalReturnAmount())
                .replacementTotalAmount(r.getReplacementTotalAmount())
                .netRefundAmount(r.getNetRefundAmount())
                .additionalPaymentAmount(r.getAdditionalPaymentAmount())
                .refundPaymentMethod(r.getRefundPaymentMethod())
                .refundPaymentReference(r.getRefundPaymentReference())
                .additionalPaymentMethod(r.getAdditionalPaymentMethod())
                .additionalPaymentReference(r.getAdditionalPaymentReference())
                .returnedItems(dto.getReturnItems())
                .exchangeItems(dto.getExchangeItems())
                .receiptFooterMessage(footerMsg)
                .build();
    }

    // Helper: Gapless Return/Exchange Sequence
    private String generateSequenceNumber(String tenantId, String defaultPrefix) {
        ReturnSequence seq = returnSequenceRepository.findByTenantIdWithLock(tenantId).orElseGet(() -> {
            ReturnSequence newSeq = ReturnSequence.builder()
                    .tenantId(tenantId)
                    .lastNumber(0L)
                    .prefix(defaultPrefix)
                    .build();
            return returnSequenceRepository.saveAndFlush(newSeq);
        });

        long nextSeq = seq.getLastNumber() + 1;
        seq.setLastNumber(nextSeq);
        returnSequenceRepository.save(seq);

        int currentYear = LocalDate.now(ZoneOffset.UTC).getYear();
        return String.format("%s-%d-%05d", defaultPrefix, currentYear, nextSeq);
    }

    private ReturnResponseDto mapToDto(ProductReturn r) {
        List<ReturnItemDto> returnItemDtos = new ArrayList<>();
        if (r.getReturnItems() != null) {
            for (ReturnItem item : r.getReturnItems()) {
                returnItemDtos.add(ReturnItemDto.builder()
                        .id(item.getId())
                        .saleItemId(item.getSaleItem().getId())
                        .returnedVariantId(item.getReturnedVariant().getId())
                        .productName(item.getProductName())
                        .articleNumber(item.getArticleNumber())
                        .brandName(item.getBrandName())
                        .sizeSystem(item.getSizeSystem())
                        .sizeValue(item.getSizeValue())
                        .color(item.getColor())
                        .sku(item.getSku())
                        .quantity(item.getQuantity())
                        .unitPrice(item.getUnitPrice())
                        .totalRefundAmount(item.getTotalRefundAmount())
                        .itemCondition(item.getItemCondition())
                        .restocked(item.getRestocked())
                        .conditionNotes(item.getConditionNotes())
                        .build());
            }
        }

        List<ExchangeItemDto> exchangeItemDtos = new ArrayList<>();
        if (r.getExchangeItems() != null) {
            for (ExchangeItem item : r.getExchangeItems()) {
                exchangeItemDtos.add(ExchangeItemDto.builder()
                        .id(item.getId())
                        .replacementVariantId(item.getReplacementVariant().getId())
                        .productName(item.getProductName())
                        .articleNumber(item.getArticleNumber())
                        .brandName(item.getBrandName())
                        .sizeSystem(item.getSizeSystem())
                        .sizeValue(item.getSizeValue())
                        .color(item.getColor())
                        .sku(item.getSku())
                        .quantity(item.getQuantity())
                        .unitPrice(item.getUnitPrice())
                        .totalPrice(item.getTotalPrice())
                        .build());
            }
        }

        return ReturnResponseDto.builder()
                .id(r.getId())
                .returnNumber(r.getReturnNumber())
                .returnType(r.getReturnType())
                .saleId(r.getSale().getId())
                .originalSaleNumber(r.getOriginalSaleNumber())
                .processedByName(r.getProcessedByName())
                .customerName(r.getCustomerName())
                .customerPhone(r.getCustomerPhone())
                .totalReturnAmount(r.getTotalReturnAmount())
                .replacementTotalAmount(r.getReplacementTotalAmount())
                .netRefundAmount(r.getNetRefundAmount())
                .additionalPaymentAmount(r.getAdditionalPaymentAmount())
                .refundPaymentMethod(r.getRefundPaymentMethod())
                .refundPaymentReference(r.getRefundPaymentReference())
                .additionalPaymentMethod(r.getAdditionalPaymentMethod())
                .additionalPaymentReference(r.getAdditionalPaymentReference())
                .reason(r.getReason())
                .notes(r.getNotes())
                .returnItems(returnItemDtos)
                .exchangeItems(exchangeItemDtos)
                .createdAt(r.getCreatedAt())
                .build();
    }

    private String requireTenantId() {
        String tenantId = TenantContext.getTenantId();
        if (!StringUtils.hasText(tenantId)) {
            throw new IllegalStateException("Active tenant context is missing");
        }
        return tenantId;
    }
}
