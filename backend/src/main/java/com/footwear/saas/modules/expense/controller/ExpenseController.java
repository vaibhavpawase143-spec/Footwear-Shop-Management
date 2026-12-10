package com.footwear.saas.modules.expense.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.expense.dto.ExpenseDtos.CreateExpenseRequest;
import com.footwear.saas.modules.expense.dto.ExpenseDtos.StoreExpenseDto;
import com.footwear.saas.modules.expense.service.ExpenseService;
import com.footwear.saas.multitenancy.TenantContext;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/expenses")
public class ExpenseController {

    private final ExpenseService expenseService;

    public ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ApiResponse<List<StoreExpenseDto>> listExpenses(
            @RequestParam(required = false) Long locationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok(expenseService.listExpenses(TenantContext.getTenantId(), locationId, principal));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<StoreExpenseDto>> createExpense(
            @Valid @RequestBody CreateExpenseRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Expense recorded", expenseService.createExpense(TenantContext.getTenantId(), principal, request)));
    }
}
