package com.footwear.saas.modules.purchase.service;

import com.footwear.saas.common.exception.ResourceNotFoundException;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.locations.service.LocationService;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.*;
import com.footwear.saas.modules.purchase.entity.Supplier;
import com.footwear.saas.modules.purchase.entity.SupplierLedgerEntry;
import com.footwear.saas.modules.purchase.entity.SupplierPayment;
import com.footwear.saas.modules.purchase.repository.SupplierLedgerEntryRepository;
import com.footwear.saas.modules.purchase.repository.SupplierPaymentRepository;
import com.footwear.saas.modules.purchase.repository.SupplierRepository;
import com.footwear.saas.modules.reports.entity.StaffReportPermission;
import com.footwear.saas.modules.reports.repository.StaffReportPermissionRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class SupplierPaymentService {

    private final SupplierRepository supplierRepository;
    private final SupplierLedgerEntryRepository ledgerRepository;
    private final SupplierPaymentRepository paymentRepository;
    private final LocationService locationService;
    private final StaffReportPermissionRepository permissionRepository;

    public SupplierPaymentService(
            SupplierRepository supplierRepository,
            SupplierLedgerEntryRepository ledgerRepository,
            SupplierPaymentRepository paymentRepository,
            LocationService locationService,
            StaffReportPermissionRepository permissionRepository
    ) {
        this.supplierRepository = supplierRepository;
        this.ledgerRepository = ledgerRepository;
        this.paymentRepository = paymentRepository;
        this.locationService = locationService;
        this.permissionRepository = permissionRepository;
    }

    @Transactional
    public void recordGrnBillEntry(String tenantId, Long supplierId, Long grnId, String grnNumber, BigDecimal amount, String username) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        Supplier supplier = supplierRepository.findByIdAndTenantId(supplierId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found: " + supplierId));
        BigDecimal before = supplier.getCurrentPayableBalance() != null ? supplier.getCurrentPayableBalance() : BigDecimal.ZERO;
        BigDecimal after = before.add(amount);
        supplier.setCurrentPayableBalance(after);
        supplierRepository.save(supplier);

        ledgerRepository.save(SupplierLedgerEntry.builder()
                .tenantId(tenantId)
                .supplierId(supplierId)
                .grnId(grnId)
                .entryType("GRN_BILL")
                .amount(amount)
                .balanceBefore(before)
                .balanceAfter(after)
                .paymentMethod("GRN")
                .referenceNumber(grnNumber)
                .notes("Payable recorded for GRN " + grnNumber)
                .createdBy(username)
                .build());
    }

    @Transactional
    public void recordPurchaseReturnEntry(String tenantId, Long supplierId, Long grnId, String returnNumber, BigDecimal amount, String username) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        Supplier supplier = supplierRepository.findByIdAndTenantId(supplierId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found: " + supplierId));
        BigDecimal before = supplier.getCurrentPayableBalance() != null ? supplier.getCurrentPayableBalance() : BigDecimal.ZERO;
        BigDecimal after = before.subtract(amount);
        supplier.setCurrentPayableBalance(after);
        supplierRepository.save(supplier);

        ledgerRepository.save(SupplierLedgerEntry.builder()
                .tenantId(tenantId)
                .supplierId(supplierId)
                .grnId(grnId)
                .entryType("PURCHASE_RETURN")
                .amount(amount)
                .balanceBefore(before)
                .balanceAfter(after)
                .paymentMethod("DEBIT_NOTE")
                .referenceNumber(returnNumber)
                .notes("Payable reduced for Purchase Return " + returnNumber)
                .createdBy(username)
                .build());
    }

    @Transactional(readOnly = true)
    public List<SupplierLedgerEntryDto> getSupplierLedger(String tenantId, Long supplierId, UserPrincipal principal) {
        validatePurchaseFinancialAccess(tenantId, principal);
        supplierRepository.findByIdAndTenantId(supplierId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found: " + supplierId));
        return ledgerRepository.findByTenantIdAndSupplierIdOrderByCreatedAtDesc(tenantId, supplierId)
                .stream()
                .map(e -> SupplierLedgerEntryDto.builder()
                        .id(e.getId())
                        .supplierId(e.getSupplierId())
                        .grnId(e.getGrnId())
                        .entryType(e.getEntryType())
                        .amount(e.getAmount())
                        .balanceBefore(e.getBalanceBefore())
                        .balanceAfter(e.getBalanceAfter())
                        .paymentMethod(e.getPaymentMethod())
                        .referenceNumber(e.getReferenceNumber())
                        .notes(e.getNotes())
                        .createdBy(e.getCreatedBy())
                        .createdAt(e.getCreatedAt())
                        .build())
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SupplierPaymentDto> listPayments(String tenantId, Long supplierId, UserPrincipal principal) {
        validatePurchaseFinancialAccess(tenantId, principal);
        Map<Long, String> supNames = new HashMap<>();
        supplierRepository.findByTenantIdOrderByNameAsc(tenantId).forEach(s -> supNames.put(s.getId(), s.getName()));

        List<SupplierPayment> list = supplierId != null
                ? paymentRepository.findByTenantIdAndSupplierIdOrderByCreatedAtDesc(tenantId, supplierId)
                : paymentRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);

        return list.stream().map(p -> mapPayment(p, supNames.getOrDefault(p.getSupplierId(), "Supplier #" + p.getSupplierId()))).toList();
    }

    @Transactional
    public SupplierPaymentDto recordPayment(String tenantId, UserPrincipal principal, RecordSupplierPaymentRequest request) {
        validatePurchaseFinancialAccess(tenantId, principal);
        Long locationId = locationService.resolveAndValidateLocationForUser(tenantId, request.getLocationId(), principal);
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Payment amount must be greater than zero");
        }

        Supplier supplier = supplierRepository.findByIdAndTenantId(request.getSupplierId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found: " + request.getSupplierId()));

        String voucher = "PAY-" + LocalDate.now().toString().replace("-", "") + "-"
                + String.format("%04d", paymentRepository.countByTenantId(tenantId) + 1)
                + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        String method = request.getPaymentMethod().trim().toUpperCase();
        String username = principal != null ? principal.getUsername() : "SYSTEM";

        SupplierPayment saved = paymentRepository.save(SupplierPayment.builder()
                .tenantId(tenantId)
                .voucherNumber(voucher)
                .supplierId(supplier.getId())
                .grnId(request.getGrnId())
                .locationId(locationId)
                .amount(request.getAmount())
                .paymentMethod(method)
                .transactionReference(request.getTransactionReference())
                .notes(request.getNotes())
                .paidBy(username)
                .build());

        BigDecimal before = supplier.getCurrentPayableBalance() != null ? supplier.getCurrentPayableBalance() : BigDecimal.ZERO;
        BigDecimal after = before.subtract(request.getAmount());
        supplier.setCurrentPayableBalance(after);
        supplierRepository.save(supplier);

        ledgerRepository.save(SupplierLedgerEntry.builder()
                .tenantId(tenantId)
                .supplierId(supplier.getId())
                .grnId(request.getGrnId())
                .entryType("PAYMENT")
                .amount(request.getAmount())
                .balanceBefore(before)
                .balanceAfter(after)
                .paymentMethod(method)
                .referenceNumber(voucher)
                .notes(request.getNotes() != null ? request.getNotes() : "Vendor payment " + voucher)
                .createdBy(username)
                .build());

        return mapPayment(saved, supplier.getName());
    }

    private void validatePurchaseFinancialAccess(String tenantId, UserPrincipal principal) {
        if (principal == null) return;
        boolean isOwnerOrAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SHOP_OWNER".equals(a.getAuthority()) || "ROLE_SUPER_ADMIN".equals(a.getAuthority()));
        if (isOwnerOrAdmin) return;
        StaffReportPermission perm = permissionRepository.findByTenantIdAndUserId(tenantId, principal.getId()).orElse(null);
        if (perm == null || !Boolean.TRUE.equals(perm.getCanViewPurchases())) {
            throw new AccessDeniedException("Staff does not have permission to access supplier ledger or payments");
        }
    }

    private SupplierPaymentDto mapPayment(SupplierPayment p, String supplierName) {
        return SupplierPaymentDto.builder()
                .id(p.getId())
                .voucherNumber(p.getVoucherNumber())
                .supplierId(p.getSupplierId())
                .supplierName(supplierName)
                .grnId(p.getGrnId())
                .locationId(p.getLocationId())
                .amount(p.getAmount())
                .paymentMethod(p.getPaymentMethod())
                .transactionReference(p.getTransactionReference())
                .notes(p.getNotes())
                .paidBy(p.getPaidBy())
                .createdAt(p.getCreatedAt())
                .build();
    }
}
