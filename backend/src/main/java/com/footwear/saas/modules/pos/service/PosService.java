package com.footwear.saas.modules.pos.service;

import com.footwear.saas.common.exception.ResourceNotFoundException;
import com.footwear.saas.multitenancy.TenantContext;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.service.AuditLogService;
import com.footwear.saas.modules.catalog.entity.ProductVariant;
import com.footwear.saas.modules.billing.dto.BillCustomizationDto;
import com.footwear.saas.modules.billing.service.BillCustomizationService;
import com.footwear.saas.modules.catalog.repository.ProductVariantRepository;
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
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class PosService {

    private static final Logger log = LoggerFactory.getLogger(PosService.class);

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
            BillCustomizationService billCustomizationService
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
    }

    @Transactional
    public SaleDto checkout(CheckoutRequest request, Long salespersonId, String salespersonName, HttpServletRequest httpRequest) {
        String tenantId = TenantContext.getTenantId();
        if (tenantId == null || tenantId.isBlank()) {
            throw new SecurityException("No tenant context available for POS checkout");
        }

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
        if (request.getPayments() == null || request.getPayments().isEmpty()) {
            throw new IllegalArgumentException("At least one payment record (CASH or UPI) is required");
        }

        User salesperson = userRepository.findById(salespersonId)
                .orElseThrow(() -> new ResourceNotFoundException("Salesperson user not found: " + salespersonId));

        TenantSettings settings = tenantSettingsRepository.findById(tenantId).orElse(null);

        // 2. Validate discounts against shop policy
        BigDecimal discountPct = request.getDiscountPercentage() != null ? request.getDiscountPercentage() : BigDecimal.ZERO;
        BigDecimal discountAmt = request.getDiscountAmount() != null ? request.getDiscountAmount() : BigDecimal.ZERO;

        if (settings != null) {
            BigDecimal maxAllowedDiscount = settings.getMaxDiscountPercentage() != null
                    ? settings.getMaxDiscountPercentage()
                    : new BigDecimal("100.00");
            if (discountPct.compareTo(maxAllowedDiscount) > 0) {
                throw new IllegalArgumentException("Discount percentage " + discountPct + "% exceeds shop maximum allowed discount of " + maxAllowedDiscount + "%");
            }
        }

        // 3. Acquire pessimistic lock on sequence to ensure unique gapless sale numbers per tenant
        SaleSequence seq = saleSequenceRepository.findByTenantIdWithLock(tenantId).orElseGet(() -> {
            SaleSequence newSeq = SaleSequence.builder()
                    .tenantId(tenantId)
                    .lastNumber(0L)
                    .prefix("INV")
                    .build();
            return saleSequenceRepository.saveAndFlush(newSeq);
        });
        long nextSeq = seq.getLastNumber() + 1;
        seq.setLastNumber(nextSeq);
        saleSequenceRepository.save(seq);

        int currentYear = LocalDate.now(ZoneOffset.UTC).getYear();
        String saleNumber = String.format("%s-%d-%05d", seq.getPrefix(), currentYear, nextSeq);

        // 4. Process line items: pessimistic stock locking, stock re-check, and atomic deduction
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal itemDiscountsTotal = BigDecimal.ZERO;
        List<SaleItem> saleItems = new ArrayList<>();

        for (CartItemRequest itemReq : request.getItems()) {
            ProductVariant variant = productVariantRepository.findByIdAndTenantIdWithDetails(itemReq.getVariantId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Product variant not found: " + itemReq.getVariantId()));

            // Pessimistic lock on inventory balance
            Inventory inventory = inventoryRepository.findByTenantIdAndVariantIdWithLock(tenantId, variant.getId())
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

        // 6. Validate payments (Cash & UPI ONLY)
        BigDecimal totalPaid = BigDecimal.ZERO;
        for (PaymentRequest pReq : request.getPayments()) {
            String method = pReq.getPaymentMethod().toUpperCase().trim();
            if (!method.equals("CASH") && !method.equals("UPI")) {
                throw new IllegalArgumentException("Unsupported payment method '" + method + "'. Only CASH and UPI are allowed.");
            }
            totalPaid = totalPaid.add(pReq.getAmount());
        }

        if (totalPaid.compareTo(grandTotal) < 0) {
            throw new IllegalArgumentException("Total payment of " + totalPaid + " is less than grand total of " + grandTotal);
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
                .saleNumber(saleNumber)
                .publicAccessToken(publicAccessToken)
                .templateSnapshot(templateSnapshot)
                .idempotencyKey(request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()
                        ? request.getIdempotencyKey().trim() : null)
                .salesperson(salesperson)
                .salespersonName(salespersonName)
                .customerName(request.getCustomerName())
                .customerPhone(request.getCustomerPhone())
                .subtotal(subtotal)
                .taxRate(taxRate)
                .taxAmount(taxAmount)
                .discountPercentage(discountPct)
                .discountAmount(finalDiscountAmount)
                .grandTotal(grandTotal)
                .paymentStatus("COMPLETED")
                .notes(request.getNotes())
                .build();

        for (SaleItem item : saleItems) {
            item.setSale(sale);
            sale.getItems().add(item);
        }

        for (PaymentRequest pReq : request.getPayments()) {
            SalePayment payment = SalePayment.builder()
                    .sale(sale)
                    .tenantId(tenantId)
                    .paymentMethod(pReq.getPaymentMethod().toUpperCase().trim())
                    .amount(pReq.getAmount())
                    .upiReference(pReq.getUpiReference())
                    .status("COMPLETED")
                    .build();
            sale.getPayments().add(payment);
        }

        Sale savedSale = saleRepository.save(sale);

        // Audit Event
        auditLogService.logEvent(
                tenantId,
                salespersonId,
                salespersonName,
                "SALE_COMPLETED",
                "Sale #" + saleNumber + " completed for grand total " + grandTotal + " (" + request.getPayments().size() + " payments)",
                httpRequest
        );

        log.info("Sale successfully completed: {} for tenant: {}, grandTotal: {}", saleNumber, tenantId, grandTotal);
        return mapToSaleDto(savedSale);
    }

    @Transactional(readOnly = true)
    public Page<SaleDto> searchSales(String search, Instant startDate, Instant endDate, Pageable pageable) {
        String tenantId = TenantContext.getTenantId();
        return saleRepository.searchSales(tenantId, search, startDate, endDate, pageable)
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
        String tenantId = TenantContext.getTenantId();
        String trimmed = code.trim();

        // 1. Check SKU
        Optional<ProductVariant> variantOpt = productVariantRepository.findByTenantIdAndSkuIgnoreCase(tenantId, trimmed);
        if (variantOpt.isEmpty()) {
            // 2. Check Barcode
            variantOpt = productVariantRepository.findByTenantIdAndBarcodeIgnoreCase(tenantId, trimmed);
        }

        ProductVariant variant = variantOpt.orElseThrow(() ->
                new ResourceNotFoundException("No variant found matching SKU or barcode: " + code));

        return mapToPosVariantDto(variant, tenantId);
    }

    @Transactional(readOnly = true)
    public List<PosVariantDto> searchVariants(String search) {
        String tenantId = TenantContext.getTenantId();
        String query = (search != null) ? search.trim() : "";
        List<ProductVariant> variants = productVariantRepository.searchActiveVariantsForPos(
                tenantId, query, PageRequest.of(0, 30));

        return variants.stream()
                .map(v -> mapToPosVariantDto(v, tenantId))
                .toList();
    }

    private PosVariantDto mapToPosVariantDto(ProductVariant v, String tenantId) {
        Integer stock = inventoryRepository.findByTenantIdAndVariantId(tenantId, v.getId())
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
                .customerName(sale.getCustomerName())
                .customerPhone(sale.getCustomerPhone())
                .subtotal(sale.getSubtotal())
                .taxRate(sale.getTaxRate())
                .taxAmount(sale.getTaxAmount())
                .discountPercentage(sale.getDiscountPercentage())
                .discountAmount(sale.getDiscountAmount())
                .grandTotal(sale.getGrandTotal())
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
        PublicInvoiceDto dto = getPublicInvoice(token);
        String publicInvoiceUrl = (baseUrl != null) ? baseUrl + "/public/invoice/" + token : null;
        byte[] pdf = invoicePdfService.generateInvoicePdf(dto, publicInvoiceUrl, lang);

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

    @Transactional
    public WhatsAppShareDto generateWhatsAppShare(Long saleId, String customPhone, String baseUrl) {
        String tenantId = TenantContext.getTenantId();
        Sale sale = saleRepository.findByIdAndTenantIdWithDetails(saleId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Sale not found with id: " + saleId));

        String targetPhone = (customPhone != null && !customPhone.isBlank())
                ? customPhone.trim()
                : sale.getCustomerPhone();

        if (targetPhone == null || targetPhone.isBlank()) {
            throw new IllegalArgumentException("Customer phone number is required to generate a WhatsApp invoice link");
        }

        String cleanPhone = targetPhone.replaceAll("[^0-9]", "");
        if (cleanPhone.length() == 10) {
            cleanPhone = "91" + cleanPhone; // Default to India prefix if 10 digits provided
        }

        Tenant tenant = tenantRepository.findById(tenantId).orElse(null);
        String storeName = tenant != null ? tenant.getName() : "Footwear Shop";
        String currency = tenant != null ? tenant.getCurrency() : "INR";
        String publicUrl = (baseUrl != null ? baseUrl : "https://footwear.saas") + "/public/invoice/" + sale.getPublicAccessToken();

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

        String whatsappUrl = "https://wa.me/" + cleanPhone + "?text=" + URLEncoder.encode(messageText, StandardCharsets.UTF_8);

        invoiceDeliveryLogRepository.save(InvoiceDeliveryLog.builder()
                .tenantId(tenantId)
                .sale(sale)
                .channel("WHATSAPP_LINK")
                .recipientPhone(cleanPhone)
                .initiatedBy(sale.getSalespersonName())
                .status("INITIATED")
                .build());

        return WhatsAppShareDto.builder()
                .whatsappUrl(whatsappUrl)
                .recipientPhone(cleanPhone)
                .invoiceUrl(publicUrl)
                .messageText(messageText)
                .deliveryStatus("LINK_GENERATED")
                .build();
    }

    @Transactional(readOnly = true)
    public byte[] getSalePdfForTenant(Long saleId, String lang, String baseUrl) {
        String tenantId = TenantContext.getTenantId();
        Sale sale = saleRepository.findByIdAndTenantIdWithDetails(saleId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Sale not found with id: " + saleId));

        Tenant tenant = tenantRepository.findById(tenantId).orElse(null);
        TenantSettings settings = tenantSettingsRepository.findById(tenantId).orElse(null);

        PublicInvoiceDto dto = mapToPublicInvoiceDto(sale, tenant, settings);
        String publicInvoiceUrl = (baseUrl != null ? baseUrl : "https://footwear.saas") + "/public/invoice/" + sale.getPublicAccessToken();
        return invoicePdfService.generateInvoicePdf(dto, publicInvoiceUrl, lang);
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
                .payments(payments)
                .build();
    }
}
