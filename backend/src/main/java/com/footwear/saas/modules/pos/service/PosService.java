package com.footwear.saas.modules.pos.service;

import com.footwear.saas.common.exception.ResourceConflictException;
import com.footwear.saas.common.exception.ResourceNotFoundException;
import org.springframework.security.access.AccessDeniedException;
import com.footwear.saas.multitenancy.TenantContext;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.service.AuditLogService;
import com.footwear.saas.modules.catalog.entity.ProductVariant;
import com.footwear.saas.modules.billing.dto.BillCustomizationDto;
import com.footwear.saas.modules.billing.service.BillCustomizationService;
import com.footwear.saas.modules.catalog.repository.ProductVariantRepository;
import com.footwear.saas.modules.customer.entity.Customer;
import com.footwear.saas.modules.customer.service.CustomerLedgerService;
import com.footwear.saas.modules.inventory.entity.Inventory;
import com.footwear.saas.modules.inventory.entity.StockMovement;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.inventory.repository.StockMovementRepository;
import com.footwear.saas.modules.pos.dto.*;
import com.footwear.saas.modules.pos.entity.InvoiceDeliveryLog;
import com.footwear.saas.modules.pos.entity.Sale;
import com.footwear.saas.modules.pos.entity.SaleItem;
import com.footwear.saas.modules.pos.entity.SalePayment;
import com.footwear.saas.modules.pos.entity.SaleSequence;
import com.footwear.saas.modules.pos.repository.InvoiceDeliveryLogRepository;
import com.footwear.saas.modules.pos.repository.SalePaymentRepository;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.pos.repository.SaleSequenceRepository;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.entity.TenantSettings;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.modules.tenant.repository.TenantSettingsRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class PosService {

    private static final Logger log = LoggerFactory.getLogger(PosService.class);

    @org.springframework.beans.factory.annotation.Value("${app.frontend.base-url:}")
    private String configuredFrontendBaseUrl;

    private final SaleRepository saleRepository;
    private final SaleSequenceRepository saleSequenceRepository;
    private final SalePaymentRepository salePaymentRepository;
    private final ProductVariantRepository productVariantRepository;
    private final InventoryRepository inventoryRepository;
    private final StockMovementRepository stockMovementRepository;
    private final TenantRepository tenantRepository;
    private final TenantSettingsRepository tenantSettingsRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;
    private final InvoicePdfService invoicePdfService;
    private final InvoiceDeliveryLogRepository invoiceDeliveryLogRepository;
    private final BillCustomizationService billCustomizationService;
    private final CustomerLedgerService customerLedgerService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.footwear.saas.modules.reports.cache.ReportCacheInvalidator reportCacheInvalidator;

    @org.springframework.beans.factory.annotation.Autowired
    private com.footwear.saas.modules.locations.service.LocationService locationService;

    public PosService(
            SaleRepository saleRepository,
            SaleSequenceRepository saleSequenceRepository,
            SalePaymentRepository salePaymentRepository,
            ProductVariantRepository productVariantRepository,
            InventoryRepository inventoryRepository,
            StockMovementRepository stockMovementRepository,
            TenantRepository tenantRepository,
            TenantSettingsRepository tenantSettingsRepository,
            UserRepository userRepository,
            AuditLogService auditLogService,
            InvoicePdfService invoicePdfService,
            InvoiceDeliveryLogRepository invoiceDeliveryLogRepository,
            BillCustomizationService billCustomizationService,
            CustomerLedgerService customerLedgerService
    ) {
        this.saleRepository = saleRepository;
        this.saleSequenceRepository = saleSequenceRepository;
        this.salePaymentRepository = salePaymentRepository;
        this.productVariantRepository = productVariantRepository;
        this.inventoryRepository = inventoryRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.tenantRepository = tenantRepository;
        this.tenantSettingsRepository = tenantSettingsRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
        this.invoicePdfService = invoicePdfService;
        this.invoiceDeliveryLogRepository = invoiceDeliveryLogRepository;
        this.billCustomizationService = billCustomizationService;
        this.customerLedgerService = customerLedgerService;
    }

    @Transactional
    public SaleDto checkout(CheckoutRequest request, Long salespersonId, String salespersonName, HttpServletRequest httpRequest) {
        String tenantId = TenantContext.getTenantId();
        if (tenantId == null || tenantId.isBlank()) {
            throw new SecurityException("No tenant context available for POS checkout");
        }
        Long locationId = locationService.resolveLocationId(tenantId, request.getLocationId());

        // 1. Idempotency check: if sale already exists with key, return it without duplicate deduction
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<Sale> existing = saleRepository.findByTenantIdAndIdempotencyKey(tenantId, request.getIdempotencyKey().trim());
            if (existing.isPresent()) {
                log.info("Idempotent checkout hit for key '{}' in tenant '{}'. Returning existing sale: {}",
                        request.getIdempotencyKey(), tenantId, existing.get().getSaleNumber());
                return mapToSaleDto(existing.get());
            }
        }

        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new IllegalArgumentException("Cart cannot be empty");
        }
        boolean isCreditAllowed = Boolean.TRUE.equals(request.getAllowCredit()) ||
                (request.getCustomerPhone() != null && !request.getCustomerPhone().isBlank());
        if ((request.getPayments() == null || request.getPayments().isEmpty()) && !isCreditAllowed) {
            throw new IllegalArgumentException("At least one payment record (CASH or UPI) is required, or specify customer for credit sale");
        }

        User salesperson = userRepository.findById(salespersonId)
                .orElseThrow(() -> new ResourceNotFoundException("Salesperson user not found: " + salespersonId));

        TenantSettings settings = tenantSettingsRepository.findById(tenantId).orElse(null);

        // 2. Validate discounts against shop policy and caller role
        boolean isOwnerOrAdmin = salesperson.getRoles() != null && salesperson.getRoles().stream()
                .anyMatch(r -> "ROLE_SHOP_OWNER".equalsIgnoreCase(r.getName()) || "ROLE_SUPER_ADMIN".equalsIgnoreCase(r.getName()));

        BigDecimal discountPct = request.getDiscountPercentage() != null ? request.getDiscountPercentage() : BigDecimal.ZERO;
        BigDecimal discountAmt = request.getDiscountAmount() != null ? request.getDiscountAmount() : BigDecimal.ZERO;

        boolean hasItemDiscount = request.getItems() != null && request.getItems().stream()
                .anyMatch(item -> item.getDiscountAmount() != null && item.getDiscountAmount().compareTo(BigDecimal.ZERO) > 0);

        if (!isOwnerOrAdmin && settings != null && !Boolean.TRUE.equals(settings.getAllowStaffDiscount())) {
            if (discountPct.compareTo(BigDecimal.ZERO) > 0 || discountAmt.compareTo(BigDecimal.ZERO) > 0 || hasItemDiscount) {
                throw new AccessDeniedException("Staff discounts are disabled for this shop. Unauthorized discount request rejected.");
            }
        }

        if (settings != null) {
            BigDecimal maxAllowedDiscount = settings.getMaxDiscountPercentage() != null
                    ? settings.getMaxDiscountPercentage()
                    : new BigDecimal("100.00");
            if (discountPct.compareTo(maxAllowedDiscount) > 0) {
                throw new IllegalArgumentException("Discount percentage " + discountPct + "% exceeds shop maximum allowed discount of " + maxAllowedDiscount + "%");
            }
        }

        // 3. Acquire pessimistic lock on sequence to ensure unique gapless sale numbers per tenant
        saleSequenceRepository.insertSequenceIfNotExists(tenantId);
        SaleSequence seq = saleSequenceRepository.findByTenantIdWithLock(tenantId)
                .orElseThrow(() -> new IllegalStateException("Sale sequence record could not be obtained for tenant: " + tenantId));
        long nextSeq = seq.getLastNumber() + 1;
        seq.setLastNumber(nextSeq);
        saleSequenceRepository.save(seq);

        int currentYear = LocalDate.now(ZoneOffset.UTC).getYear();
        String saleNumber = String.format("%s-%d-%05d", seq.getPrefix(), currentYear, nextSeq);

        // 4. Pre-process & aggregate duplicate variant items in cart
        Map<Long, CartItemRequest> aggregatedMap = new LinkedHashMap<>();
        for (CartItemRequest itemReq : request.getItems()) {
            if (itemReq.getVariantId() == null) {
                throw new IllegalArgumentException("Variant ID cannot be null");
            }
            if (itemReq.getQuantity() == null || itemReq.getQuantity() <= 0) {
                throw new IllegalArgumentException("Item quantity must be a positive integer");
            }
            BigDecimal lineDisc = itemReq.getDiscountAmount() != null ? itemReq.getDiscountAmount() : BigDecimal.ZERO;
            if (lineDisc.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Item discount amount cannot be negative");
            }
            if (lineDisc.scale() > 2) {
                throw new IllegalArgumentException("Item discount amount cannot have more than 2 decimal places");
            }

            aggregatedMap.compute(itemReq.getVariantId(), (k, existing) -> {
                if (existing == null) {
                    return CartItemRequest.builder()
                            .variantId(itemReq.getVariantId())
                            .quantity(itemReq.getQuantity())
                            .discountAmount(lineDisc)
                            .build();
                } else {
                    return CartItemRequest.builder()
                            .variantId(k)
                            .quantity(existing.getQuantity() + itemReq.getQuantity())
                            .discountAmount(existing.getDiscountAmount().add(lineDisc))
                            .build();
                }
            });
        }

        // Process line items: pessimistic stock locking, stock re-check, and atomic deduction
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal itemDiscountsTotal = BigDecimal.ZERO;
        List<SaleItem> saleItems = new ArrayList<>();

        for (CartItemRequest itemReq : aggregatedMap.values()) {
            ProductVariant variant = productVariantRepository.findByIdAndTenantIdWithDetails(itemReq.getVariantId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Product variant not found: " + itemReq.getVariantId()));

            if ("ARCHIVED".equalsIgnoreCase(variant.getStatus()) ||
                    (variant.getProduct() != null && "ARCHIVED".equalsIgnoreCase(variant.getProduct().getStatus()))) {
                throw new ResourceConflictException("Cannot sell archived product or variant: " + variant.getSku() + ". Archived items cannot be selected for new billing.");
            }

            // Pessimistic lock on inventory balance
            Inventory inventory = inventoryRepository.findByTenantIdAndLocationIdAndVariantIdWithLock(tenantId, locationId, variant.getId())
                    .orElseThrow(() -> new IllegalStateException("No inventory record found for variant SKU: " + variant.getSku()));

            if (inventory.getQuantity() < itemReq.getQuantity()) {
                throw new IllegalStateException("Insufficient stock for " + variant.getProduct().getName()
                        + " (Size: " + variant.getSizeValue() + ", Color: " + variant.getColor()
                        + ", SKU: " + variant.getSku() + "). Available: " + inventory.getQuantity()
                        + ", Requested: " + itemReq.getQuantity());
            }

            int prevQty = inventory.getQuantity();
            int newQty = prevQty - itemReq.getQuantity();
            inventory.setQuantity(newQty);
            inventoryRepository.save(inventory);

            // Record stock movement
            StockMovement movement = StockMovement.builder()
                    .tenantId(tenantId)
                    .locationId(locationId)
                    .variant(variant)
                    .movementType("SALE")
                    .quantity(-itemReq.getQuantity())
                    .balanceBefore(prevQty)
                    .balanceAfter(newQty)
                    .reason("Sale " + saleNumber)
                    .referenceNumber(saleNumber)
                    .performedBy(salespersonName)
                    .build();
            stockMovementRepository.save(movement);

            BigDecimal unitPrice = variant.getSellingPrice();
            BigDecimal mrp = variant.getMrp();
            BigDecimal lineGross = unitPrice.multiply(BigDecimal.valueOf(itemReq.getQuantity()));
            BigDecimal lineDisc = itemReq.getDiscountAmount() != null ? itemReq.getDiscountAmount() : BigDecimal.ZERO;
            BigDecimal lineTotal = lineGross.subtract(lineDisc).max(BigDecimal.ZERO);

            subtotal = subtotal.add(lineGross);
            itemDiscountsTotal = itemDiscountsTotal.add(lineDisc);

            SaleItem saleItem = SaleItem.builder()
                    .tenantId(tenantId)
                    .variant(variant)
                    .productName(variant.getProduct().getName())
                    .articleNumber(variant.getProduct().getArticleNumber())
                    .brandName(variant.getProduct().getBrand() != null ? variant.getProduct().getBrand().getName() : "")
                    .sizeSystem(variant.getSizeSystem() != null ? variant.getSizeSystem().getCode() : "EU")
                    .sizeValue(variant.getSizeValue())
                    .color(variant.getColor())
                    .sku(variant.getSku())
                    .barcode(variant.getBarcode())
                    .unitPrice(unitPrice)
                    .mrp(mrp)
                    .unitCostSnapshot(variant.getAvgUnitCost() != null ? variant.getAvgUnitCost() : BigDecimal.ZERO)
                    .quantity(itemReq.getQuantity())
                    .discountAmount(lineDisc)
                    .itemTotal(lineTotal)
                    .build();

            saleItems.add(saleItem);
        }

        // 5. Calculate overall discount and taxes
        BigDecimal overallDiscount = BigDecimal.ZERO;
        if (discountPct.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal remainingBeforeOverall = subtotal.subtract(itemDiscountsTotal).max(BigDecimal.ZERO);
            overallDiscount = remainingBeforeOverall.multiply(discountPct)
                    .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        } else if (discountAmt.compareTo(BigDecimal.ZERO) > 0) {
            overallDiscount = discountAmt;
        }

        BigDecimal finalDiscountAmount = itemDiscountsTotal.add(overallDiscount);
        BigDecimal taxRate = (settings != null && settings.getDefaultTaxRate() != null)
                ? settings.getDefaultTaxRate()
                : BigDecimal.ZERO;
        BigDecimal taxableAmount = subtotal.subtract(finalDiscountAmount).max(BigDecimal.ZERO);
        BigDecimal taxAmount = taxableAmount.multiply(taxRate)
                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        BigDecimal grandTotal = taxableAmount.add(taxAmount).setScale(2, RoundingMode.HALF_UP);

        // 6. Validate payments (Cash & UPI), calculate change and outstanding balance
        BigDecimal totalTendered = BigDecimal.ZERO;
        BigDecimal totalUpi = BigDecimal.ZERO;

        if (request.getPayments() != null) {
            for (PaymentRequest pReq : request.getPayments()) {
                if (pReq.getAmount() == null || pReq.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
                    throw new IllegalArgumentException("Payment amount must be greater than zero");
                }
                if (pReq.getAmount().scale() > 2) {
                    throw new IllegalArgumentException("Payment amount cannot have more than 2 decimal places");
                }
                String method = pReq.getPaymentMethod() != null ? pReq.getPaymentMethod().toUpperCase().trim() : "";
                if (!method.equals("CASH") && !method.equals("UPI")) {
                    throw new IllegalArgumentException("Unsupported payment method '" + method + "'. Only CASH and UPI are allowed.");
                }
                if (method.equals("UPI")) {
                    totalUpi = totalUpi.add(pReq.getAmount());
                }
                totalTendered = totalTendered.add(pReq.getAmount());
            }
        }

        // Strict UPI overpayment rejection
        if (totalUpi.compareTo(grandTotal) > 0) {
            throw new IllegalArgumentException("UPI payment amount (" + totalUpi + ") cannot exceed total payable amount (" + grandTotal + ")");
        }

        BigDecimal changeAmount = BigDecimal.ZERO;
        BigDecimal appliedPaidAmount;
        if (totalTendered.compareTo(grandTotal) >= 0) {
            appliedPaidAmount = grandTotal;
            changeAmount = totalTendered.subtract(grandTotal);
        } else {
            appliedPaidAmount = totalTendered;
        }

        BigDecimal dueAmount = grandTotal.subtract(appliedPaidAmount).max(BigDecimal.ZERO);
        Customer customer = null;

        if (dueAmount.compareTo(BigDecimal.ZERO) > 0) {
            // Partial payment or full credit sale (Udhari)
            if (request.getCustomerPhone() == null || request.getCustomerPhone().isBlank()) {
                throw new IllegalArgumentException("Customer phone number is required for credit / partial payment sales (Udhari)");
            }
            customer = customerLedgerService.getOrCreateCustomer(tenantId, request.getCustomerName(), request.getCustomerPhone());
        } else if (request.getCustomerPhone() != null && !request.getCustomerPhone().isBlank()) {
            customer = customerLedgerService.getOrCreateCustomer(tenantId, request.getCustomerName(), request.getCustomerPhone());
        }

        String paymentStatus;
        if (dueAmount.compareTo(BigDecimal.ZERO) == 0) {
            paymentStatus = "COMPLETED";
        } else if (appliedPaidAmount.compareTo(BigDecimal.ZERO) > 0) {
            paymentStatus = "PARTIALLY_PAID";
        } else {
            paymentStatus = "UNPAID";
        }

        // 7. Assemble and persist Sale
        String publicAccessToken = UUID.randomUUID().toString().replace("-", "");

        // Phase 9: Snapshot current bill customization for template preservation
        String templateSnapshot = null;
        try {
            BillCustomizationDto currentCustomization = billCustomizationService.getCustomizationForTenant(tenantId);
            templateSnapshot = billCustomizationService.serializeSnapshot(currentCustomization);
        } catch (Exception e) {
            log.warn("Could not capture bill customization snapshot for sale {}: {}", saleNumber, e.getMessage());
        }

        Sale sale = Sale.builder()
                .tenantId(tenantId)
                .locationId(locationId)
                .saleNumber(saleNumber)
                .publicAccessToken(publicAccessToken)
                .templateSnapshot(templateSnapshot)
                .idempotencyKey(request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()
                        ? request.getIdempotencyKey().trim() : null)
                .salesperson(salesperson)
                .salespersonName(salespersonName)
                .customer(customer)
                .customerName(request.getCustomerName())
                .customerPhone(request.getCustomerPhone())
                .subtotal(subtotal)
                .taxRate(taxRate)
                .taxAmount(taxAmount)
                .discountPercentage(discountPct)
                .discountAmount(finalDiscountAmount)
                .grandTotal(grandTotal)
                .paidAmount(appliedPaidAmount)
                .changeAmount(changeAmount)
                .dueAmount(dueAmount)
                .dueDate(request.getDueDate())
                .paymentStatus(paymentStatus)
                .notes(request.getNotes())
                .build();

        for (SaleItem item : saleItems) {
            item.setSale(sale);
            sale.getItems().add(item);
        }

        // Apply payment amounts: do not record change as an additional payment
        BigDecimal remainingChangeToDeduct = changeAmount;
        if (request.getPayments() != null) {
            for (PaymentRequest pReq : request.getPayments()) {
                String method = pReq.getPaymentMethod().toUpperCase().trim();
                BigDecimal recordedAmount = pReq.getAmount();
                if ("CASH".equals(method) && remainingChangeToDeduct.compareTo(BigDecimal.ZERO) > 0) {
                    if (recordedAmount.compareTo(remainingChangeToDeduct) >= 0) {
                        recordedAmount = recordedAmount.subtract(remainingChangeToDeduct);
                        remainingChangeToDeduct = BigDecimal.ZERO;
                    } else {
                        remainingChangeToDeduct = remainingChangeToDeduct.subtract(recordedAmount);
                        recordedAmount = BigDecimal.ZERO;
                    }
                }
                if (recordedAmount.compareTo(BigDecimal.ZERO) > 0) {
                    SalePayment payment = SalePayment.builder()
                            .sale(sale)
                            .tenantId(tenantId)
                            .paymentMethod(method)
                            .amount(recordedAmount)
                            .upiReference(pReq.getUpiReference())
                            .status("COMPLETED")
                            .build();
                    sale.getPayments().add(payment);
                }
            }
        }

        Sale savedSale = saleRepository.save(sale);

        // Record credit in customer ledger if there is an outstanding due
        if (dueAmount.compareTo(BigDecimal.ZERO) > 0 && customer != null) {
            customerLedgerService.recordCreditSale(tenantId, customer, savedSale, dueAmount, salespersonName);
        }

        // Audit Event
        auditLogService.logEvent(
                tenantId,
                salespersonId,
                salespersonName,
                "SALE_COMPLETED",
                "Sale #" + saleNumber + " completed for grand total " + grandTotal + " (Paid: " + appliedPaidAmount + ", Due: " + dueAmount + ", Status: " + paymentStatus + ")",
                httpRequest
        );

        log.info("Sale successfully completed: {} for tenant: {}, grandTotal: {}", saleNumber, tenantId, grandTotal);
        if (reportCacheInvalidator != null) {
            reportCacheInvalidator.invalidateAfterCommit(
                    tenantId,
                    com.footwear.saas.modules.reports.cache.CacheDomain.SALES,
                    com.footwear.saas.modules.reports.cache.CacheDomain.INVENTORY,
                    com.footwear.saas.modules.reports.cache.CacheDomain.LEDGER,
                    com.footwear.saas.modules.reports.cache.CacheDomain.GST,
                    com.footwear.saas.modules.reports.cache.CacheDomain.SCORE
            );
        }
        return mapToSaleDto(savedSale);
    }

    @Transactional(readOnly = true)
    public Page<SaleDto> searchSales(String search, Instant startDate, Instant endDate, Pageable pageable) {
        String tenantId = TenantContext.getTenantId();
        String normalizedSearch = (search != null) ? search.trim() : "";
        return saleRepository.searchSales(tenantId, normalizedSearch, startDate, endDate, pageable)
                .map(this::mapToSaleDto);
    }

    @Transactional(readOnly = true)
    public SaleDto getSaleById(Long id) {
        String tenantId = TenantContext.getTenantId();
        Sale sale = saleRepository.findByIdAndTenantIdWithDetails(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Sale not found with id: " + id));
        return mapToSaleDto(sale);
    }

    @Transactional(readOnly = true)
    public DigitalReceiptDto getReceipt(Long id) {
        String tenantId = TenantContext.getTenantId();
        Sale sale = saleRepository.findByIdAndTenantIdWithDetails(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Sale not found with id: " + id));

        Tenant tenant = tenantRepository.findById(tenantId).orElse(null);
        TenantSettings settings = tenantSettingsRepository.findById(tenantId).orElse(null);

        String storeAddress = tenant != null ? String.join(", ",
                filterNonNull(tenant.getAddress(), tenant.getCity(), tenant.getState(), tenant.getPostalCode(), tenant.getCountry())) : "";

        List<DigitalReceiptDto.ReceiptItemDto> items = sale.getItems().stream().map(item ->
                DigitalReceiptDto.ReceiptItemDto.builder()
                        .productName(item.getProductName())
                        .articleNumber(item.getArticleNumber())
                        .brandName(item.getBrandName())
                        .sizeValue(item.getSizeValue())
                        .color(item.getColor())
                        .sku(item.getSku())
                        .quantity(item.getQuantity())
                        .unitPrice(item.getUnitPrice())
                        .mrp(item.getMrp())
                        .discountAmount(item.getDiscountAmount())
                        .totalPrice(item.getItemTotal())
                        .build()
        ).toList();

        List<SalePaymentDto> payments = sale.getPayments().stream().map(this::mapPaymentToDto).toList();

        // Phase 9: Resolve customization from historical snapshot or tenant current
        BillCustomizationDto customization = null;
        if (sale.getTemplateSnapshot() != null && !sale.getTemplateSnapshot().isBlank()) {
            customization = billCustomizationService.deserializeSnapshot(sale.getTemplateSnapshot());
        }
        if (customization == null) {
            customization = billCustomizationService.getCustomizationForTenant(tenantId);
        }

        return DigitalReceiptDto.builder()
                .storeName(tenant != null ? tenant.getName() : "Footwear Shop")
                .storeAddress(storeAddress)
                .storePhone(tenant != null ? tenant.getPhone() : "")
                .storeEmail(tenant != null ? tenant.getEmail() : "")
                .taxNumber(tenant != null ? tenant.getTaxNumber() : "")
                .currency(tenant != null ? tenant.getCurrency() : "USD")
                .receiptHeaderMessage(settings != null ? settings.getReceiptHeaderMessage() : "")
                .receiptFooterMessage(settings != null ? settings.getReceiptFooterMessage() : "Thank you for shopping with us!")
                .customization(customization)
                .saleId(sale.getId())
                .saleNumber(sale.getSaleNumber())
                .publicAccessToken(sale.getPublicAccessToken())
                .createdAt(sale.getCreatedAt())
                .salespersonName(sale.getSalespersonName())
                .customerName(sale.getCustomerName())
                .customerPhone(sale.getCustomerPhone())
                .items(items)
                .subtotal(sale.getSubtotal())
                .discountAmount(sale.getDiscountAmount())
                .taxAmount(sale.getTaxAmount())
                .grandTotal(sale.getGrandTotal())
                .paidAmount(sale.getPaidAmount())
                .changeAmount(sale.getChangeAmount())
                .dueAmount(sale.getDueAmount())
                .payments(payments)
                .build();
    }

    @Transactional(readOnly = true)
    public SalesDailySummaryDto getTodaySummary() {
        String tenantId = TenantContext.getTenantId();
        Instant startOfDay = LocalDate.now(ZoneOffset.UTC).atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant endOfDay = LocalDate.now(ZoneOffset.UTC).plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);

        long count = saleRepository.countSalesForPeriod(tenantId, startOfDay, endOfDay);
        BigDecimal totalRevenue = saleRepository.calculateSalesTotalForPeriod(tenantId, startOfDay, endOfDay);
        BigDecimal cashRevenue = saleRepository.calculatePaymentTotalByMethod(tenantId, "CASH", startOfDay, endOfDay);
        BigDecimal upiRevenue = saleRepository.calculatePaymentTotalByMethod(tenantId, "UPI", startOfDay, endOfDay);

        return SalesDailySummaryDto.builder()
                .totalSalesCount(count)
                .totalRevenue(totalRevenue != null ? totalRevenue : BigDecimal.ZERO)
                .cashRevenue(cashRevenue != null ? cashRevenue : BigDecimal.ZERO)
                .upiRevenue(upiRevenue != null ? upiRevenue : BigDecimal.ZERO)
                .totalDiscountGiven(BigDecimal.ZERO)
                .build();
    }

    @Transactional(readOnly = true)
    public PosVariantDto findVariantByBarcodeOrSku(String code) {
        return findVariantByBarcodeOrSku(code, null);
    }

    @Transactional
    public PosVariantDto findVariantByBarcodeOrSku(String code, Long locationId) {
        String tenantId = TenantContext.getTenantId();
        Long effectiveLocationId = locationService.resolveLocationId(tenantId, locationId);
        String trimmed = code.trim();

        // 1. Check SKU
        Optional<ProductVariant> variantOpt = productVariantRepository.findByTenantIdAndSkuIgnoreCase(tenantId, trimmed);
        if (variantOpt.isEmpty()) {
            // 2. Check Barcode
            variantOpt = productVariantRepository.findByTenantIdAndBarcodeIgnoreCase(tenantId, trimmed);
        }

        ProductVariant variant = variantOpt.orElseThrow(() ->
                new ResourceNotFoundException("No variant found matching SKU or barcode: " + code));

        return mapToPosVariantDto(variant, tenantId, effectiveLocationId);
    }

    @Transactional
    public List<PosVariantDto> searchVariants(String search) {
        return searchVariants(search, null);
    }

    @Transactional
    public List<PosVariantDto> searchVariants(String search, Long locationId) {
        String tenantId = TenantContext.getTenantId();
        Long effectiveLocationId = locationService.resolveLocationId(tenantId, locationId);
        String query = (search != null) ? search.trim() : "";
        List<ProductVariant> variants = productVariantRepository.searchActiveVariantsForPos(
                tenantId, query, PageRequest.of(0, 30));

        return variants.stream()
                .map(v -> mapToPosVariantDto(v, tenantId, effectiveLocationId))
                .toList();
    }

    private PosVariantDto mapToPosVariantDto(ProductVariant v, String tenantId, Long locationId) {
        Long resolvedLocId = locationService.resolveLocationId(tenantId, locationId);
        Integer stock = inventoryRepository.findByTenantIdAndLocationIdAndVariantId(tenantId, resolvedLocId, v.getId())
                .map(Inventory::getQuantity)
                .orElse(0);

        return PosVariantDto.builder()
                .id(v.getId())
                .productId(v.getProduct().getId())
                .productName(v.getProduct().getName())
                .articleNumber(v.getProduct().getArticleNumber())
                .brandName(v.getProduct().getBrand() != null ? v.getProduct().getBrand().getName() : "")
                .categoryName(v.getProduct().getCategory() != null ? v.getProduct().getCategory().getName() : "")
                .sizeSystemCode(v.getSizeSystem() != null ? v.getSizeSystem().getCode() : "EU")
                .sizeValue(v.getSizeValue())
                .color(v.getColor())
                .sku(v.getSku())
                .barcode(v.getBarcode())
                .sellingPrice(v.getSellingPrice())
                .mrp(v.getMrp())
                .availableStock(stock)
                .status(v.getStatus())
                .build();
    }

    private SaleDto mapToSaleDto(Sale sale) {
        List<SaleItemDto> items = (sale.getItems() != null) ? sale.getItems().stream().map(item ->
                SaleItemDto.builder()
                        .id(item.getId())
                        .variantId(item.getVariant() != null ? item.getVariant().getId() : null)
                        .productName(item.getProductName())
                        .articleNumber(item.getArticleNumber())
                        .brandName(item.getBrandName())
                        .sizeSystem(item.getSizeSystem())
                        .sizeValue(item.getSizeValue())
                        .color(item.getColor())
                        .sku(item.getSku())
                        .barcode(item.getBarcode())
                        .unitPrice(item.getUnitPrice())
                        .mrp(item.getMrp())
                        .quantity(item.getQuantity())
                        .discountAmount(item.getDiscountAmount())
                        .itemTotal(item.getItemTotal())
                        .build()
        ).toList() : List.of();

        List<SalePaymentDto> payments = (sale.getPayments() != null) ? sale.getPayments().stream()
                .map(this::mapPaymentToDto).toList() : List.of();

        return SaleDto.builder()
                .id(sale.getId())
                .saleNumber(sale.getSaleNumber())
                .publicAccessToken(sale.getPublicAccessToken())
                .salespersonId(sale.getSalesperson() != null ? sale.getSalesperson().getId() : null)
                .salespersonName(sale.getSalespersonName())
                .customerId(sale.getCustomer() != null ? sale.getCustomer().getId() : null)
                .customerName(sale.getCustomerName())
                .customerPhone(sale.getCustomerPhone())
                .subtotal(sale.getSubtotal())
                .taxRate(sale.getTaxRate())
                .taxAmount(sale.getTaxAmount())
                .discountPercentage(sale.getDiscountPercentage())
                .discountAmount(sale.getDiscountAmount())
                .grandTotal(sale.getGrandTotal())
                .paidAmount(sale.getPaidAmount())
                .changeAmount(sale.getChangeAmount())
                .dueAmount(sale.getDueAmount())
                .dueDate(sale.getDueDate())
                .paymentStatus(sale.getPaymentStatus())
                .notes(sale.getNotes())
                .items(items)
                .payments(payments)
                .createdAt(sale.getCreatedAt())
                .build();
    }

    private SalePaymentDto mapPaymentToDto(SalePayment payment) {
        return SalePaymentDto.builder()
                .id(payment.getId())
                .paymentMethod(payment.getPaymentMethod())
                .amount(payment.getAmount())
                .upiReference(payment.getUpiReference())
                .status(payment.getStatus())
                .createdAt(payment.getCreatedAt())
                .build();
    }

    private List<String> filterNonNull(String... items) {
        List<String> result = new ArrayList<>();
        for (String item : items) {
            if (item != null && !item.isBlank()) {
                result.add(item.trim());
            }
        }
        return result;
    }

    // =========================================================================
    // PHASE 7: Digital Invoices, QR Code Delivery, PDF Generation & WhatsApp
    // =========================================================================

    @Transactional(readOnly = true)
    public PublicInvoiceDto getPublicInvoice(String token) {
        if (token == null || token.isBlank()) {
            throw new ResourceNotFoundException("Invoice not found or link is invalid");
        }
        Sale sale = saleRepository.findByPublicAccessToken(token.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found or link has expired"));

        Tenant tenant = tenantRepository.findById(sale.getTenantId()).orElse(null);
        TenantSettings settings = tenantSettingsRepository.findById(sale.getTenantId()).orElse(null);

        return mapToPublicInvoiceDto(sale, tenant, settings);
    }

    @Transactional
    public byte[] getPublicInvoicePdf(String token, String lang, String baseUrl) {
        return getPublicInvoicePdf(token, lang, "A4", baseUrl);
    }

    @Transactional
    public byte[] getPublicInvoicePdf(String token, String lang, String format, String baseUrl) {
        PublicInvoiceDto dto = getPublicInvoice(token);
        String publicInvoiceUrl = (baseUrl != null) ? baseUrl + "/public/invoice/" + token : null;
        byte[] pdf = invoicePdfService.generateInvoicePdf(dto, publicInvoiceUrl, lang, format);

        try {
            Sale sale = saleRepository.findByPublicAccessToken(token.trim()).orElse(null);
            if (sale != null) {
                invoiceDeliveryLogRepository.save(InvoiceDeliveryLog.builder()
                        .tenantId(sale.getTenantId())
                        .sale(sale)
                        .channel("PDF_DOWNLOAD")
                        .recipientPhone(dto.getCustomerPhone())
                        .initiatedBy("CUSTOMER")
                        .status("INITIATED")
                        .build());
            }
        } catch (Exception e) {
            log.warn("Could not log PDF download: {}", e.getMessage());
        }

        return pdf;
    }

    @Transactional
    public byte[] getPublicInvoiceQr(String token, String baseUrl) {
        getPublicInvoice(token); // Validates existence
        String invoiceUrl = (baseUrl != null) ? baseUrl + "/public/invoice/" + token : "https://footwear.saas/public/invoice/" + token;
        byte[] qr = invoicePdfService.generateQrCodeBytes(invoiceUrl, 260, 260);

        try {
            Sale sale = saleRepository.findByPublicAccessToken(token.trim()).orElse(null);
            if (sale != null) {
                invoiceDeliveryLogRepository.save(InvoiceDeliveryLog.builder()
                        .tenantId(sale.getTenantId())
                        .sale(sale)
                        .channel("QR_SCAN")
                        .recipientPhone(sale.getCustomerPhone())
                        .initiatedBy("SCANNER")
                        .status("INITIATED")
                        .build());
            }
        } catch (Exception e) {
            log.warn("Could not log QR scan: {}", e.getMessage());
        }

        return qr;
    }

    private record PreparedDigitalShare(Sale sale, String cleanPhone, String publicUrl, String messageText) {}

    private PreparedDigitalShare prepareDigitalShare(Long saleId, String customPhone, String baseUrl, String channelName) {
        String tenantId = TenantContext.getTenantId();
        Sale sale = saleRepository.findByIdAndTenantIdWithDetails(saleId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Sale not found with id: " + saleId));

        String targetPhone = (customPhone != null && !customPhone.isBlank())
                ? customPhone.trim()
                : sale.getCustomerPhone();

        if (targetPhone == null || targetPhone.isBlank()) {
            throw new IllegalArgumentException("Customer phone number is required to generate a " + channelName + " invoice link");
        }

        String cleanPhone = targetPhone.replaceAll("[^0-9]", "");
        if (cleanPhone.length() == 10) {
            cleanPhone = "91" + cleanPhone; // Default to India prefix if 10 digits provided
        }

        Tenant tenant = tenantRepository.findById(tenantId).orElse(null);
        String storeName = tenant != null ? tenant.getName() : "Footwear Shop";
        String currency = tenant != null ? tenant.getCurrency() : "INR";
        String resolvedBase = (configuredFrontendBaseUrl != null && !configuredFrontendBaseUrl.isBlank())
                ? configuredFrontendBaseUrl.replaceAll("/+$", "")
                : (baseUrl != null && !baseUrl.isBlank() ? baseUrl.replaceAll("/+$", "") : "https://footwear.saas");
        String publicUrl = resolvedBase + "/?invoice=" + sale.getPublicAccessToken();

        String customerGreeting = (sale.getCustomerName() != null && !sale.getCustomerName().isBlank())
                ? sale.getCustomerName()
                : "Valued Customer";

        String messageText = String.format(
                "Hello %s, thank you for shopping at %s! Your invoice #%s for %s %.2f is ready.\n\nView and download your digital bill here:\n%s\n\nThank you for choosing us!",
                customerGreeting,
                storeName,
                sale.getSaleNumber(),
                currency,
                sale.getGrandTotal(),
                publicUrl
        );

        return new PreparedDigitalShare(sale, cleanPhone, publicUrl, messageText);
    }

    @Transactional
    public WhatsAppShareDto generateWhatsAppShare(Long saleId, String customPhone, String baseUrl) {
        String tenantId = TenantContext.getTenantId();
        PreparedDigitalShare prepared = prepareDigitalShare(saleId, customPhone, baseUrl, "WhatsApp");
        String whatsappUrl = "https://wa.me/" + prepared.cleanPhone() + "?text=" + URLEncoder.encode(prepared.messageText(), StandardCharsets.UTF_8);

        invoiceDeliveryLogRepository.save(InvoiceDeliveryLog.builder()
                .tenantId(tenantId)
                .sale(prepared.sale())
                .channel("WHATSAPP_LINK")
                .recipientPhone(prepared.cleanPhone())
                .initiatedBy(prepared.sale().getSalespersonName())
                .status("INITIATED")
                .build());

        return WhatsAppShareDto.builder()
                .whatsappUrl(whatsappUrl)
                .recipientPhone(prepared.cleanPhone())
                .invoiceUrl(prepared.publicUrl())
                .messageText(prepared.messageText())
                .deliveryStatus("LINK_GENERATED")
                .build();
    }

    @Transactional(readOnly = true)
    public SmsShareDto generateSmsShare(Long saleId, String customPhone, String baseUrl) {
        PreparedDigitalShare prepared = prepareDigitalShare(saleId, customPhone, baseUrl, "SMS");
        String encodedBody = URLEncoder.encode(prepared.messageText(), StandardCharsets.UTF_8).replace("+", "%20");
        String smsUrl = "sms:+" + prepared.cleanPhone() + "?body=" + encodedBody;

        return SmsShareDto.builder()
                .smsUrl(smsUrl)
                .recipientPhone(prepared.cleanPhone())
                .invoiceUrl(prepared.publicUrl())
                .messageText(prepared.messageText())
                .deliveryStatus("LINK_GENERATED")
                .build();
    }

    @Transactional(readOnly = true)
    public byte[] generateEscPosReceipt(Long saleId, int widthMm) {
        DigitalReceiptDto receipt = getReceipt(saleId);
        int cols = widthMm == 58 ? 32 : 48;
        String sep = "-".repeat(cols);
        String eqSep = "=".repeat(cols);

        StringBuilder sb = new StringBuilder();
        // ESC @ (init), ESC a 1 (center align)
        sb.append("\u001B@");
        sb.append("\u001Ba\u0001");
        sb.append(truncateEsc(receipt.getStoreName() != null ? receipt.getStoreName().toUpperCase() : "FOOTWEAR SHOP", cols)).append('\n');
        if (receipt.getStoreAddress() != null && !receipt.getStoreAddress().isBlank()) {
            sb.append(truncateEsc(receipt.getStoreAddress(), cols)).append('\n');
        }
        if (receipt.getStorePhone() != null && !receipt.getStorePhone().isBlank()) {
            sb.append(truncateEsc("Ph: " + receipt.getStorePhone(), cols)).append('\n');
        }
        if (receipt.getTaxNumber() != null && !receipt.getTaxNumber().isBlank()) {
            sb.append(truncateEsc("GSTIN: " + receipt.getTaxNumber(), cols)).append('\n');
        }
        // Left align
        sb.append("\u001Ba\u0000");
        sb.append(eqSep).append('\n');
        sb.append("Invoice: ").append(receipt.getSaleNumber()).append('\n');
        sb.append("Staff:   ").append(receipt.getSalespersonName() != null ? receipt.getSalespersonName() : "-").append('\n');
        if (receipt.getCustomerName() != null && !receipt.getCustomerName().isBlank()) {
            sb.append("Cust:    ").append(receipt.getCustomerName()).append('\n');
        }
        sb.append(sep).append('\n');

        if (receipt.getItems() != null) {
            for (DigitalReceiptDto.ReceiptItemDto item : receipt.getItems()) {
                String nameLine = truncateEsc(item.getProductName() + " (" + item.getSizeValue() + ")", cols);
                sb.append(nameLine).append('\n');
                String left = String.format("  %d x %.2f", item.getQuantity(), item.getUnitPrice());
                String right = String.format("%.2f", item.getTotalPrice());
                sb.append(padColumns(left, right, cols)).append('\n');
            }
        }
        sb.append(sep).append('\n');
        sb.append(padColumns("Subtotal:", String.format("%.2f", receipt.getSubtotal()), cols)).append('\n');
        if (receipt.getDiscountAmount() != null && receipt.getDiscountAmount().compareTo(BigDecimal.ZERO) > 0) {
            sb.append(padColumns("Discount:", "-" + String.format("%.2f", receipt.getDiscountAmount()), cols)).append('\n');
        }
        if (receipt.getTaxAmount() != null && receipt.getTaxAmount().compareTo(BigDecimal.ZERO) > 0) {
            sb.append(padColumns("GST Tax:", String.format("%.2f", receipt.getTaxAmount()), cols)).append('\n');
        }
        sb.append(eqSep).append('\n');
        sb.append(padColumns("GRAND TOTAL:", String.format("%.2f", receipt.getGrandTotal()), cols)).append('\n');
        if (receipt.getPaidAmount() != null) {
            sb.append(padColumns("Paid:", String.format("%.2f", receipt.getPaidAmount()), cols)).append('\n');
        }
        if (receipt.getDueAmount() != null && receipt.getDueAmount().compareTo(BigDecimal.ZERO) > 0) {
            sb.append(padColumns("Due:", String.format("%.2f", receipt.getDueAmount()), cols)).append('\n');
        }
        sb.append(sep).append('\n');
        sb.append("\u001Ba\u0001");
        sb.append(truncateEsc(
                receipt.getReceiptFooterMessage() != null && !receipt.getReceiptFooterMessage().isBlank()
                        ? receipt.getReceiptFooterMessage()
                        : "Thank you for shopping!",
                cols)).append('\n');
        sb.append("\n\n\n");
        // GS V 66 0 (partial cut)
        sb.append("\u001DVB\u0000");

        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private String truncateEsc(String text, int maxLen) {
        if (text == null) return "";
        return text.length() <= maxLen ? text : text.substring(0, maxLen);
    }

    private String padColumns(String left, String right, int width) {
        int spaces = Math.max(1, width - left.length() - right.length());
        return truncateEsc(left + " ".repeat(spaces) + right, width);
    }

    @Transactional(readOnly = true)
    public byte[] getSalePdfForTenant(Long saleId, String lang, String baseUrl) {
        return getSalePdfForTenant(saleId, lang, "A4", baseUrl);
    }

    @Transactional(readOnly = true)
    public byte[] getSalePdfForTenant(Long saleId, String lang, String format, String baseUrl) {
        String tenantId = TenantContext.getTenantId();
        Sale sale = saleRepository.findByIdAndTenantIdWithDetails(saleId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Sale not found with id: " + saleId));

        Tenant tenant = tenantRepository.findById(tenantId).orElse(null);
        TenantSettings settings = tenantSettingsRepository.findById(tenantId).orElse(null);

        PublicInvoiceDto dto = mapToPublicInvoiceDto(sale, tenant, settings);
        String publicInvoiceUrl = (baseUrl != null ? baseUrl : "https://footwear.saas") + "/public/invoice/" + sale.getPublicAccessToken();
        return invoicePdfService.generateInvoicePdf(dto, publicInvoiceUrl, lang, format);
    }

    public PublicInvoiceDto mapToPublicInvoiceDto(Sale sale, Tenant tenant, TenantSettings settings) {
        String storeAddress = tenant != null ? String.join(", ",
                filterNonNull(tenant.getAddress(), tenant.getCity(), tenant.getState(), tenant.getPostalCode(), tenant.getCountry())) : "";

        List<PublicInvoiceDto.PublicInvoiceItemDto> items = sale.getItems().stream().map(item ->
                PublicInvoiceDto.PublicInvoiceItemDto.builder()
                        .productName(item.getProductName())
                        .articleNumber(item.getArticleNumber())
                        .brandName(item.getBrandName())
                        .sizeSystem(item.getSizeSystem())
                        .sizeValue(item.getSizeValue())
                        .color(item.getColor())
                        .sku(item.getSku())
                        .quantity(item.getQuantity())
                        .unitPrice(item.getUnitPrice())
                        .mrp(item.getMrp())
                        .discountAmount(item.getDiscountAmount())
                        .itemTotal(item.getItemTotal())
                        .build()
        ).toList();

        List<PublicInvoiceDto.PublicPaymentDto> payments = sale.getPayments().stream().map(p ->
                PublicInvoiceDto.PublicPaymentDto.builder()
                        .paymentMethod(p.getPaymentMethod())
                        .amount(p.getAmount())
                        .upiReference(p.getUpiReference())
                        .createdAt(p.getCreatedAt())
                        .build()
        ).toList();

        // Phase 9: Resolve customization from snapshot or tenant
        BillCustomizationDto customization = null;
        if (sale.getTemplateSnapshot() != null && !sale.getTemplateSnapshot().isBlank()) {
            customization = billCustomizationService.deserializeSnapshot(sale.getTemplateSnapshot());
        }
        if (customization == null) {
            customization = billCustomizationService.getCustomizationForTenant(sale.getTenantId());
        }

        return PublicInvoiceDto.builder()
                .storeName(tenant != null ? tenant.getName() : "Footwear Shop")
                .storeAddress(storeAddress)
                .storePhone(tenant != null ? tenant.getPhone() : "")
                .storeEmail(tenant != null ? tenant.getEmail() : "")
                .taxNumber(tenant != null ? tenant.getTaxNumber() : "")
                .currency(tenant != null ? tenant.getCurrency() : "INR")
                .receiptHeaderMessage(settings != null ? settings.getReceiptHeaderMessage() : "")
                .receiptFooterMessage(settings != null ? settings.getReceiptFooterMessage() : "Thank you for shopping with us!")
                .customization(customization)
                .saleNumber(sale.getSaleNumber())
                .publicAccessToken(sale.getPublicAccessToken())
                .createdAt(sale.getCreatedAt())
                .customerName(sale.getCustomerName())
                .customerPhone(sale.getCustomerPhone())
                .items(items)
                .subtotal(sale.getSubtotal())
                .discountAmount(sale.getDiscountAmount())
                .taxAmount(sale.getTaxAmount())
                .grandTotal(sale.getGrandTotal())
                .paidAmount(sale.getPaidAmount())
                .changeAmount(sale.getChangeAmount())
                .dueAmount(sale.getDueAmount())
                .payments(payments)
                .build();
    }
}
