package com.footwear.saas.modules.customer.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.customer.dto.*;
import com.footwear.saas.modules.customer.service.CustomerLedgerService;
import com.footwear.saas.multitenancy.TenantContext;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/customers")
public class CustomerController {

    private final CustomerLedgerService customerLedgerService;

    public CustomerController(CustomerLedgerService customerLedgerService) {
        this.customerLedgerService = customerLedgerService;
    }

    private String requireTenant() {
        String tenantId = TenantContext.getTenantId();
        if (tenantId == null || tenantId.isBlank()) {
            throw new AccessDeniedException("Tenant context is required");
        }
        return tenantId;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<CustomerDto>> createCustomer(
            @Valid @RequestBody CreateCustomerRequest request
    ) {
        String tenantId = requireTenant();
        CustomerDto customer = customerLedgerService.createCustomer(tenantId, request);
        return ResponseEntity.ok(ApiResponse.ok("Customer created successfully", customer));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Page<CustomerDto>>> listCustomers(
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        String tenantId = requireTenant();
        Pageable pageable = PageRequest.of(page, size);
        Page<CustomerDto> result = customerLedgerService.searchCustomers(tenantId, query, pageable);
        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<CustomerDto>> getCustomer(
            @PathVariable Long id
    ) {
        String tenantId = requireTenant();
        CustomerDto customer = customerLedgerService.getCustomerById(tenantId, id);
        return ResponseEntity.ok(ApiResponse.ok(customer));
    }

    @GetMapping("/{id}/ledger")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Page<CustomerLedgerEntryDto>>> getCustomerLedger(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        String tenantId = requireTenant();
        Pageable pageable = PageRequest.of(page, size);
        Page<CustomerLedgerEntryDto> ledger = customerLedgerService.getCustomerLedger(tenantId, id, pageable);
        return ResponseEntity.ok(ApiResponse.ok(ledger));
    }

    @PostMapping("/payments/collect")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<CustomerPaymentReceiptDto>> collectPayment(
            @Valid @RequestBody CollectPaymentRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        CustomerPaymentReceiptDto receipt = customerLedgerService.collectPayment(tenantId, principal.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.ok("Payment collected successfully", receipt));
    }

    @GetMapping("/summary/outstanding")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<CustomerOutstandingSummaryDto>> getOutstandingSummary() {
        String tenantId = requireTenant();
        CustomerOutstandingSummaryDto summary = customerLedgerService.getOutstandingSummary(tenantId);
        return ResponseEntity.ok(ApiResponse.ok(summary));
    }
}

