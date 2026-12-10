package com.footwear.saas.modules.gst.service;

import com.footwear.saas.modules.gst.dto.ShopGstSettingDto;
import com.footwear.saas.modules.gst.dto.StaffGstPermissionDto;
import com.footwear.saas.modules.gst.dto.UpdateGstSettingRequestDto;
import com.footwear.saas.modules.gst.entity.GstAuditLog;
import com.footwear.saas.modules.gst.entity.ShopGstHistory;
import com.footwear.saas.modules.gst.entity.ShopGstSetting;
import com.footwear.saas.modules.gst.entity.StaffGstPermission;
import com.footwear.saas.modules.gst.repository.GstAuditLogRepository;
import com.footwear.saas.modules.gst.repository.ShopGstHistoryRepository;
import com.footwear.saas.modules.gst.repository.ShopGstSettingRepository;
import com.footwear.saas.modules.gst.repository.StaffGstPermissionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class GstSettingsService {

    public static final Pattern GSTIN_PATTERN =
            Pattern.compile("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$");

    private static final Map<String, String> STATE_CODE_MAP = Map.ofEntries(
            Map.entry("01", "Jammu and Kashmir"),
            Map.entry("02", "Himachal Pradesh"),
            Map.entry("03", "Punjab"),
            Map.entry("04", "Chandigarh"),
            Map.entry("05", "Uttarakhand"),
            Map.entry("06", "Haryana"),
            Map.entry("07", "Delhi"),
            Map.entry("08", "Rajasthan"),
            Map.entry("09", "Uttar Pradesh"),
            Map.entry("10", "Bihar"),
            Map.entry("19", "West Bengal"),
            Map.entry("24", "Gujarat"),
            Map.entry("27", "Maharashtra"),
            Map.entry("29", "Karnataka"),
            Map.entry("32", "Kerala"),
            Map.entry("33", "Tamil Nadu"),
            Map.entry("36", "Telangana"),
            Map.entry("37", "Andhra Pradesh")
    );

    private final ShopGstSettingRepository settingRepository;
    private final ShopGstHistoryRepository historyRepository;
    private final StaffGstPermissionRepository staffPermissionRepository;
    private final GstAuditLogRepository auditLogRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.footwear.saas.modules.reports.cache.ReportCacheInvalidator reportCacheInvalidator;

    @Transactional(readOnly = true)
    public ShopGstSettingDto getSettings(String tenantId) {
        return settingRepository.findByTenantId(tenantId)
                .map(this::toDto)
                .orElseGet(() -> toDto(buildDefaultSetting(tenantId)));
    }

    @Transactional(readOnly = true)
    public ShopGstSetting getEntityByTenantId(String tenantId) {
        return settingRepository.findByTenantId(tenantId)
                .orElseGet(() -> buildDefaultSetting(tenantId));
    }

    public ShopGstSetting buildDefaultSetting(String tenantId) {
        return ShopGstSetting.builder()
                .tenantId(tenantId)
                .registrationType("UNREGISTERED")
                .taxCalculationMode("EXCLUSIVE")
                .isGstEnabled(false)
                .effectiveDate(LocalDate.now())
                .build();
    }

    @Transactional
    public ShopGstSettingDto updateSettings(String tenantId, UpdateGstSettingRequestDto request, String performedBy) {
        String regType = request.getGstRegistrationType().trim().toUpperCase();
        if (!regType.matches("REGULAR|UNREGISTERED|COMPOSITION")) {
            throw new IllegalArgumentException("Invalid GST Registration Type. Allowed: REGULAR, UNREGISTERED, COMPOSITION");
        }

        String gstin = request.getGstin() != null ? request.getGstin().trim().toUpperCase() : null;
        String stateCode = request.getStateCode();
        String stateName = request.getStateName();

        if ("REGULAR".equals(regType) || "COMPOSITION".equals(regType)) {
            if (gstin == null || !GSTIN_PATTERN.matcher(gstin).matches()) {
                throw new IllegalArgumentException("Invalid GSTIN format. Must be a valid 15-character GSTIN (e.g. 27ABCDE1234F1Z5)");
            }
            stateCode = gstin.substring(0, 2);
            stateName = STATE_CODE_MAP.getOrDefault(stateCode, stateName != null ? stateName : "Unknown State (" + stateCode + ")");
        }

        ShopGstSetting existing = settingRepository.findByTenantId(tenantId)
                .orElseGet(() -> ShopGstSetting.builder().tenantId(tenantId).build());

        boolean typeChanged = existing.getRegistrationType() != null && !existing.getRegistrationType().equalsIgnoreCase(regType);
        boolean gstinChanged = existing.getGstin() != null && !existing.getGstin().equalsIgnoreCase(gstin);

        if (typeChanged || gstinChanged) {
            ShopGstHistory history = ShopGstHistory.builder()
                    .tenantId(tenantId)
                    .oldRegistrationType(existing.getRegistrationType())
                    .newRegistrationType(regType)
                    .oldGstin(existing.getGstin())
                    .newGstin(gstin)
                    .effectiveDate(request.getEffectiveFrom() != null ? request.getEffectiveFrom() : LocalDate.now())
                    .changedBy(performedBy)
                    .reason("GST Registration transition to " + regType)
                    .build();
            historyRepository.save(history);
        }

        existing.setRegistrationType(regType);
        existing.setGstin(gstin);
        existing.setLegalBusinessName(request.getLegalBusinessName());
        existing.setTradeName(request.getTradeName());
        existing.setStateCode(stateCode != null ? stateCode : "27");
        existing.setStateName(stateName != null ? stateName : "Maharashtra");
        existing.setCompositionTaxRate("COMPOSITION".equals(regType)
                ? (request.getCompositionRate() != null ? request.getCompositionRate() : new BigDecimal("1.00"))
                : BigDecimal.ZERO);
        existing.setTaxCalculationMode(request.getDefaultCalculationMode() != null ? request.getDefaultCalculationMode().toUpperCase() : "EXCLUSIVE");
        existing.setGstCertificateUrl(request.getCertificateUrl());
        existing.setIsGstEnabled(request.getIsEnabled() != null ? request.getIsEnabled() : !"UNREGISTERED".equals(regType));
        existing.setEffectiveDate(request.getEffectiveFrom() != null ? request.getEffectiveFrom() : LocalDate.now());
        existing.setUpdatedBy(performedBy);

        ShopGstSetting saved = settingRepository.save(existing);

        auditLogRepository.save(GstAuditLog.builder()
                .tenantId(tenantId)
                .entityType("SHOP_GST_SETTING")
                .entityId(saved.getId() != null ? saved.getId().toString() : "0")
                .actionType("GST_SETTINGS_UPDATE")
                .performedBy(performedBy)
                .detailsJson("Updated GST settings to type: " + regType + ", GSTIN: " + gstin)
                .build());

        if (reportCacheInvalidator != null) {
            reportCacheInvalidator.invalidateAfterCommit(
                    tenantId,
                    com.footwear.saas.modules.reports.cache.CacheDomain.GST
            );
        }
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public StaffGstPermissionDto getStaffPermission(String tenantId, Long userId) {
        return staffPermissionRepository.findByTenantIdAndUserId(tenantId, userId)
                .map(this::toPermissionDto)
                .orElseGet(() -> StaffGstPermissionDto.builder()
                        .tenantId(tenantId)
                        .staffId(userId)
                        .canCreateInvoices(true)
                        .canManagePurchases(false)
                        .canViewReports(false)
                        .build());
    }

    @Transactional
    public StaffGstPermissionDto updateStaffPermission(String tenantId, Long userId, StaffGstPermissionDto dto, String performedBy) {
        StaffGstPermission permission = staffPermissionRepository.findByTenantIdAndUserId(tenantId, userId)
                .orElseGet(() -> StaffGstPermission.builder()
                        .tenantId(tenantId)
                        .userId(userId)
                        .build());

        permission.setCanCreateInvoices(dto.getCanCreateInvoices() != null ? dto.getCanCreateInvoices() : true);
        permission.setCanManagePurchases(dto.getCanManagePurchases() != null ? dto.getCanManagePurchases() : false);
        permission.setCanViewReports(dto.getCanViewReports() != null ? dto.getCanViewReports() : false);

        StaffGstPermission saved = staffPermissionRepository.save(permission);

        auditLogRepository.save(GstAuditLog.builder()
                .tenantId(tenantId)
                .entityType("STAFF_GST_PERMISSION")
                .entityId(saved.getId() != null ? saved.getId().toString() : "0")
                .actionType("STAFF_PERMISSION_UPDATE")
                .performedBy(performedBy)
                .detailsJson("Updated permissions for user " + userId)
                .build());

        return toPermissionDto(saved);
    }

    private ShopGstSettingDto toDto(ShopGstSetting setting) {
        return ShopGstSettingDto.builder()
                .settingId(setting.getId())
                .tenantId(setting.getTenantId())
                .gstRegistrationType(setting.getRegistrationType())
                .gstin(setting.getGstin())
                .legalBusinessName(setting.getLegalBusinessName())
                .tradeName(setting.getTradeName())
                .stateCode(setting.getStateCode())
                .stateName(setting.getStateName())
                .isCompositionScheme("COMPOSITION".equalsIgnoreCase(setting.getRegistrationType()))
                .compositionRate(setting.getCompositionTaxRate())
                .defaultCalculationMode(setting.getTaxCalculationMode())
                .certificateUrl(setting.getGstCertificateUrl())
                .isEnabled(setting.getIsGstEnabled())
                .effectiveFrom(setting.getEffectiveDate())
                .createdAt(setting.getCreatedAt())
                .updatedAt(setting.getUpdatedAt())
                .build();
    }

    private StaffGstPermissionDto toPermissionDto(StaffGstPermission permission) {
        return StaffGstPermissionDto.builder()
                .permissionId(permission.getId())
                .tenantId(permission.getTenantId())
                .staffId(permission.getUserId())
                .canCreateInvoices(permission.getCanCreateInvoices())
                .canManagePurchases(permission.getCanManagePurchases())
                .canViewReports(permission.getCanViewReports())
                .build();
    }
}
