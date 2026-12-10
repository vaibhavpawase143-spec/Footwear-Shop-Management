package com.footwear.saas.modules.expense.service;

import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.expense.dto.ExpenseDtos.CreateExpenseRequest;
import com.footwear.saas.modules.expense.dto.ExpenseDtos.StoreExpenseDto;
import com.footwear.saas.modules.expense.entity.StoreExpense;
import com.footwear.saas.modules.expense.repository.StoreExpenseRepository;
import com.footwear.saas.modules.locations.dto.LocationDtos.LocationDto;
import com.footwear.saas.modules.locations.service.LocationService;
import com.footwear.saas.modules.reports.cache.CacheDomain;
import com.footwear.saas.modules.reports.cache.ReportCacheInvalidator;
import com.footwear.saas.modules.reports.entity.StaffReportPermission;
import com.footwear.saas.modules.reports.repository.StaffReportPermissionRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ExpenseService {

    private final StoreExpenseRepository expenseRepository;
    private final LocationService locationService;
    private final StaffReportPermissionRepository permissionRepository;
    private final ReportCacheInvalidator reportCacheInvalidator;

    public ExpenseService(
            StoreExpenseRepository expenseRepository,
            LocationService locationService,
            StaffReportPermissionRepository permissionRepository,
            ReportCacheInvalidator reportCacheInvalidator
    ) {
        this.expenseRepository = expenseRepository;
        this.locationService = locationService;
        this.permissionRepository = permissionRepository;
        this.reportCacheInvalidator = reportCacheInvalidator;
    }

    @Transactional(readOnly = true)
    public List<StoreExpenseDto> listExpenses(String tenantId, Long locationId, UserPrincipal principal) {
        validateExpenseAccess(tenantId, principal);
        Long effectiveLoc = locationService.resolveOptionalLocationForUser(tenantId, locationId, principal);

        List<StoreExpense> list = effectiveLoc != null
                ? expenseRepository.findByTenantIdAndLocationIdOrderByExpenseDateDescIdDesc(tenantId, effectiveLoc)
                : expenseRepository.findByTenantIdOrderByExpenseDateDescIdDesc(tenantId);

        Map<Long, String> locNames = new HashMap<>();
        for (LocationDto loc : locationService.listLocations(tenantId)) {
            locNames.put(loc.getId(), loc.getName());
        }
        return list.stream().map(e -> mapToDto(e, locNames.getOrDefault(e.getLocationId(), "Location #" + e.getLocationId()))).toList();
    }

    @Transactional
    public StoreExpenseDto createExpense(String tenantId, UserPrincipal principal, CreateExpenseRequest request) {
        validateExpenseAccess(tenantId, principal);
        Long locationId = locationService.resolveAndValidateLocationForUser(tenantId, request.getLocationId(), principal);

        String expNum = "EXP-" + LocalDate.now().toString().replace("-", "") + "-"
                + String.format("%04d", expenseRepository.countByTenantId(tenantId) + 1)
                + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();

        String username = principal != null ? principal.getUsername() : "SYSTEM";
        StoreExpense saved = expenseRepository.save(StoreExpense.builder()
                .tenantId(tenantId)
                .locationId(locationId)
                .expenseNumber(expNum)
                .category(request.getCategory().trim().toUpperCase())
                .amount(request.getAmount())
                .expenseDate(request.getExpenseDate() != null ? request.getExpenseDate() : LocalDate.now())
                .paymentMethod(request.getPaymentMethod() != null && !request.getPaymentMethod().isBlank()
                        ? request.getPaymentMethod().trim().toUpperCase() : "CASH")
                .description(request.getDescription().trim())
                .referenceNumber(request.getReferenceNumber())
                .recordedBy(username)
                .build());

        if (reportCacheInvalidator != null) {
            reportCacheInvalidator.invalidateAfterCommit(
                    tenantId, CacheDomain.SALES, CacheDomain.SCORE, CacheDomain.LOCATIONS);
        }

        String locName = locationService.listLocations(tenantId).stream()
                .filter(l -> l.getId().equals(locationId))
                .map(LocationDto::getName)
                .findFirst().orElse("Location #" + locationId);
        return mapToDto(saved, locName);
    }

    private void validateExpenseAccess(String tenantId, UserPrincipal principal) {
        if (principal == null) return;
        boolean isOwnerOrAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SHOP_OWNER".equals(a.getAuthority()) || "ROLE_SUPER_ADMIN".equals(a.getAuthority()));
        if (isOwnerOrAdmin) return;
        StaffReportPermission perm = permissionRepository.findByTenantIdAndUserId(tenantId, principal.getId()).orElse(null);
        if (perm == null || !Boolean.TRUE.equals(perm.getCanViewExpenses())) {
            throw new AccessDeniedException("Staff does not have permission to access store expenses");
        }
    }

    private StoreExpenseDto mapToDto(StoreExpense e, String locationName) {
        return StoreExpenseDto.builder()
                .id(e.getId())
                .locationId(e.getLocationId())
                .locationName(locationName)
                .expenseNumber(e.getExpenseNumber())
                .category(e.getCategory())
                .amount(e.getAmount())
                .expenseDate(e.getExpenseDate())
                .paymentMethod(e.getPaymentMethod())
                .description(e.getDescription())
                .referenceNumber(e.getReferenceNumber())
                .recordedBy(e.getRecordedBy())
                .createdAt(e.getCreatedAt())
                .build();
    }
}
