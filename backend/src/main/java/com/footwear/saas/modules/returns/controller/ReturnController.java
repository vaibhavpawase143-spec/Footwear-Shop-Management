package com.footwear.saas.modules.returns.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.returns.dto.*;
import com.footwear.saas.modules.returns.service.ReturnService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/returns")
public class ReturnController {

    private final ReturnService returnService;

    public ReturnController(ReturnService returnService) {
        this.returnService = returnService;
    }

    @GetMapping("/eligibility/{saleId}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReturnEligibilityDto>> checkEligibility(@PathVariable Long saleId) {
        ReturnEligibilityDto eligibility = returnService.checkEligibility(saleId);
        return ResponseEntity.ok(ApiResponse.ok("Eligibility verified successfully", eligibility));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReturnResponseDto>> processReturn(
            @Valid @RequestBody ProcessReturnRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        Long userId = principal != null ? principal.getId() : 1L;
        String username = principal != null ? principal.getUsername() : "STAFF";

        ReturnResponseDto result = returnService.processReturn(request, userId, username);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Return processed successfully", result));
    }

    @PostMapping("/exchange")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReturnResponseDto>> processExchange(
            @Valid @RequestBody ProcessExchangeRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        Long userId = principal != null ? principal.getId() : 1L;
        String username = principal != null ? principal.getUsername() : "STAFF";

        ReturnResponseDto result = returnService.processExchange(request, userId, username);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Shoe size exchange processed successfully", result));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Page<ReturnResponseDto>>> getReturns(
            @RequestParam(required = false) String search,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        Page<ReturnResponseDto> page = returnService.getReturns(search, pageable);
        return ResponseEntity.ok(ApiResponse.ok("Returns retrieved successfully", page));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReturnResponseDto>> getReturnById(@PathVariable Long id) {
        ReturnResponseDto result = returnService.getReturnById(id);
        return ResponseEntity.ok(ApiResponse.ok("Return retrieved successfully", result));
    }

    @GetMapping("/{id}/receipt")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReturnReceiptDto>> getReturnReceipt(@PathVariable Long id) {
        ReturnReceiptDto receipt = returnService.getReturnReceipt(id);
        return ResponseEntity.ok(ApiResponse.ok("Return receipt generated successfully", receipt));
    }
}
