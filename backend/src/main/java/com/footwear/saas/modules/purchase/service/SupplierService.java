package com.footwear.saas.modules.purchase.service;

import com.footwear.saas.common.exception.ResourceConflictException;
import com.footwear.saas.common.exception.ResourceNotFoundException;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.SaveSupplierRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.SupplierDto;
import com.footwear.saas.modules.purchase.entity.Supplier;
import com.footwear.saas.modules.purchase.repository.SupplierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SupplierService {

    private final SupplierRepository supplierRepository;

    public SupplierService(SupplierRepository supplierRepository) {
        this.supplierRepository = supplierRepository;
    }

    @Transactional(readOnly = true)
    public List<SupplierDto> listSuppliers(String tenantId) {
        return supplierRepository.findByTenantIdOrderByNameAsc(tenantId)
                .stream()
                .map(this::mapToDto)
                .toList();
    }

    @Transactional
    public SupplierDto createSupplier(String tenantId, SaveSupplierRequest request) {
        String code = request.getCode().trim().toUpperCase();
        if (supplierRepository.existsByTenantIdAndCodeIgnoreCase(tenantId, code)) {
            throw new ResourceConflictException("Supplier code already exists: " + code);
        }
        Supplier saved = supplierRepository.save(Supplier.builder()
                .tenantId(tenantId)
                .code(code)
                .name(request.getName().trim())
                .contactPerson(trimOrNull(request.getContactPerson()))
                .phone(trimOrNull(request.getPhone()))
                .email(trimOrNull(request.getEmail()))
                .gstin(trimOrNull(request.getGstin()))
                .address(trimOrNull(request.getAddress()))
                .isActive(request.getIsActive() != null ? request.getIsActive() : Boolean.TRUE)
                .build());
        return mapToDto(saved);
    }

    @Transactional
    public SupplierDto updateSupplier(String tenantId, Long id, SaveSupplierRequest request) {
        Supplier supplier = supplierRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found: " + id));
        String newCode = request.getCode().trim().toUpperCase();
        if (!supplier.getCode().equalsIgnoreCase(newCode)
                && supplierRepository.existsByTenantIdAndCodeIgnoreCase(tenantId, newCode)) {
            throw new ResourceConflictException("Supplier code already exists: " + newCode);
        }
        supplier.setCode(newCode);
        supplier.setName(request.getName().trim());
        supplier.setContactPerson(trimOrNull(request.getContactPerson()));
        supplier.setPhone(trimOrNull(request.getPhone()));
        supplier.setEmail(trimOrNull(request.getEmail()));
        supplier.setGstin(trimOrNull(request.getGstin()));
        supplier.setAddress(trimOrNull(request.getAddress()));
        if (request.getIsActive() != null) {
            supplier.setIsActive(request.getIsActive());
        }
        return mapToDto(supplierRepository.save(supplier));
    }

    @Transactional
    public void deactivateSupplier(String tenantId, Long id) {
        Supplier supplier = supplierRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found: " + id));
        supplier.setIsActive(false);
        supplierRepository.save(supplier);
    }

    private SupplierDto mapToDto(Supplier s) {
        return SupplierDto.builder()
                .id(s.getId())
                .code(s.getCode())
                .name(s.getName())
                .contactPerson(s.getContactPerson())
                .phone(s.getPhone())
                .email(s.getEmail())
                .gstin(s.getGstin())
                .address(s.getAddress())
                .isActive(s.getIsActive())
                .currentPayableBalance(s.getCurrentPayableBalance())
                .createdAt(s.getCreatedAt())
                .build();
    }

    private String trimOrNull(String v) {
        return v != null && !v.isBlank() ? v.trim() : null;
    }
}
