package com.footwear.saas.modules.tenant.service;

import com.footwear.saas.common.exception.ResourceConflictException;
import com.footwear.saas.common.exception.ResourceNotFoundException;
import com.footwear.saas.modules.auth.dto.AuthResponse;
import com.footwear.saas.modules.auth.dto.UserSummaryDto;
import com.footwear.saas.modules.auth.entity.RefreshToken;
import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RefreshTokenRepository;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.auth.service.AuditLogService;
import com.footwear.saas.modules.auth.service.EmailVerificationService;
import com.footwear.saas.modules.auth.service.TokenHashUtils;
import com.footwear.saas.modules.license.service.LicenseService;
import com.footwear.saas.modules.tenant.dto.*;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.entity.TenantSettings;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.modules.tenant.repository.TenantSettingsRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class TenantManagementService {

    public static final Set<String> RESERVED_SLUGS = Set.of(
            "admin", "api", "auth", "platform", "public", "www", "app", "system", "support"
    );

    private final TenantRepository tenantRepository;
    private final TenantSettingsRepository tenantSettingsRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final AuditLogService auditLogService;
    private final LicenseService licenseService;
    private final EmailVerificationService emailVerificationService;
    private final long refreshExpirationMs;

    public TenantManagementService(
            TenantRepository tenantRepository,
            TenantSettingsRepository tenantSettingsRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider,
            AuditLogService auditLogService,
            LicenseService licenseService,
            EmailVerificationService emailVerificationService,
            @Value("${app.jwt.refresh-expiration-ms:604800000}") long refreshExpirationMs
    ) {
        this.tenantRepository = tenantRepository;
        this.tenantSettingsRepository = tenantSettingsRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.auditLogService = auditLogService;
        this.licenseService = licenseService;
        this.emailVerificationService = emailVerificationService;
        this.refreshExpirationMs = refreshExpirationMs;
    }

    /**
     * Atomically onboards a new Footwear Tenant Shop, creates default settings,
     * and provisions the Shop Owner account in a single consistent transaction.
     */
    @Transactional
    public AuthResponse onboardTenant(TenantOnboardingRequest request, HttpServletRequest httpRequest) {
        String subdomain = request.getSubdomain().trim().toLowerCase();
        String tenantId = subdomain; // Standardized tenant identifier

        // 0. Reserved Slugs Validation
        if (RESERVED_SLUGS.contains(subdomain)) {
            throw new IllegalArgumentException("Subdomain slug '" + subdomain + "' is reserved and cannot be registered");
        }

        // 1. Uniqueness Validations
        if (tenantRepository.existsById(tenantId)) {
            throw new ResourceConflictException("Shop identifier '" + tenantId + "' is already in use");
        }
        if (tenantRepository.existsBySubdomain(subdomain)) {
            throw new ResourceConflictException("Subdomain '" + subdomain + "' is already registered");
        }

        // 2. Persist Tenant
        Tenant tenant = Tenant.builder()
                .id(tenantId)
                .name(request.getShopName().trim())
                .subdomain(subdomain)
                .status("ACTIVE")
                .phone(request.getPhone())
                .email(request.getEmail() != null ? request.getEmail().trim() : request.getOwnerEmail().trim())
                .address(request.getAddress())
                .city(request.getCity())
                .state(request.getState())
                .postalCode(request.getPostalCode())
                .country(StringUtils.hasText(request.getCountry()) ? request.getCountry().trim() : "India")
                .currency(StringUtils.hasText(request.getCurrency()) ? request.getCurrency().trim().toUpperCase() : "INR")
                .timezone(StringUtils.hasText(request.getTimezone()) ? request.getTimezone().trim() : "Asia/Kolkata")
                .taxNumber(StringUtils.hasText(request.getGstin()) ? request.getGstin().trim().toUpperCase() : null)
                .build();

        tenant = tenantRepository.save(tenant);

        // 3. Persist Default Tenant Settings
        TenantSettings settings = TenantSettings.builder()
                .tenantId(tenantId)
                .allowStaffDiscount(false)
                .maxDiscountPercentage(new BigDecimal("15.00"))
                .lowStockAlertThreshold(5)
                .enableLoyaltyPoints(true)
                .defaultTaxRate(new BigDecimal("0.00"))
                .receiptHeaderMessage(tenant.getName())
                .receiptFooterMessage("Thank you for shopping with us!")
                .build();

        tenantSettingsRepository.save(settings);

        // 3b. Initialize automatic 7-day Free Trial
        licenseService.initializeTrial(tenant, Instant.now());

        // 4. Resolve SHOP_OWNER Role
        Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER")
                .orElseThrow(() -> new ResourceNotFoundException("Role ROLE_SHOP_OWNER not found"));

        // 5. Persist Initial Shop Owner User
        User owner = User.builder()
                .tenantId(tenantId)
                .username(request.getOwnerUsername().trim())
                .email(request.getOwnerEmail().trim().toLowerCase())
                .passwordHash(passwordEncoder.encode(request.getOwnerPassword()))
                .firstName(request.getOwnerFirstName())
                .lastName(request.getOwnerLastName())
                .isActive(true)
                .emailVerified(false)
                .roles(Set.of(ownerRole))
                .build();

        owner = userRepository.save(owner);

        // 6. Issue Tokens
        String accessToken = jwtTokenProvider.generateAccessToken(owner);
        String rawRefreshToken = TokenHashUtils.generateSecureToken();
        String tokenHash = TokenHashUtils.hashToken(rawRefreshToken);
        String familyId = UUID.randomUUID().toString();

        RefreshToken refreshToken = RefreshToken.builder()
                .user(owner)
                .tokenHash(tokenHash)
                .familyId(familyId)
                .isRevoked(false)
                .expiresAt(Instant.now().plusMillis(refreshExpirationMs))
                .build();

        refreshTokenRepository.save(refreshToken);

        // 6b. Dispatch email verification token for new shop owner
        emailVerificationService.createAndSendVerificationToken(owner, httpRequest);

        // 7. Audit Event
        auditLogService.logEvent(
                tenantId,
                owner.getId(),
                owner.getUsername(),
                "TENANT_REGISTERED",
                "New footwear shop tenant registered: " + tenant.getName(),
                httpRequest
        );

        UserSummaryDto userSummary = UserSummaryDto.builder()
                .id(owner.getId())
                .tenantId(tenantId)
                .username(owner.getUsername())
                .email(owner.getEmail())
                .firstName(owner.getFirstName())
                .lastName(owner.getLastName())
                .emailVerified(owner.getEmailVerified())
                .roles(Set.of("ROLE_SHOP_OWNER"))
                .build();

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(rawRefreshToken)
                .tokenType("Bearer")
                .expiresInMs(jwtTokenProvider.getExpirationMs())
                .user(userSummary)
                .build();
    }

    @Transactional(readOnly = true)
    public TenantProfileResponse getTenantProfile(String tenantId) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + tenantId));

        long staffCount = userRepository.countByTenantId(tenantId);
        return mapToProfileResponse(tenant, staffCount);
    }

    @Transactional
    public TenantProfileResponse updateTenantProfile(
            String tenantId,
            UpdateShopProfileRequest request,
            HttpServletRequest httpRequest
    ) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + tenantId));

        if (StringUtils.hasText(request.getName())) {
            tenant.setName(request.getName().trim());
        }
        if (request.getPhone() != null) tenant.setPhone(request.getPhone().trim());
        if (request.getEmail() != null) tenant.setEmail(request.getEmail().trim());
        if (request.getAddress() != null) tenant.setAddress(request.getAddress().trim());
        if (request.getCity() != null) tenant.setCity(request.getCity().trim());
        if (request.getState() != null) tenant.setState(request.getState().trim());
        if (request.getPostalCode() != null) tenant.setPostalCode(request.getPostalCode().trim());
        if (request.getCountry() != null) tenant.setCountry(request.getCountry().trim());
        if (StringUtils.hasText(request.getCurrency())) tenant.setCurrency(request.getCurrency().trim().toUpperCase());
        if (StringUtils.hasText(request.getTimezone())) tenant.setTimezone(request.getTimezone().trim());
        if (request.getLogoUrl() != null) tenant.setLogoUrl(request.getLogoUrl().trim());
        if (request.getBusinessRegistrationNo() != null) tenant.setBusinessRegistrationNo(request.getBusinessRegistrationNo().trim());
        if (request.getTaxNumber() != null) tenant.setTaxNumber(request.getTaxNumber().trim());

        tenant = tenantRepository.save(tenant);

        auditLogService.logEvent(
                tenantId,
                null,
                "SYSTEM",
                "TENANT_PROFILE_UPDATED",
                "Shop profile updated for: " + tenant.getName(),
                httpRequest
        );

        long staffCount = userRepository.countByTenantId(tenantId);
        return mapToProfileResponse(tenant, staffCount);
    }

    @Transactional
    public TenantSettingsDto getTenantSettings(String tenantId) {
        TenantSettings settings = tenantSettingsRepository.findById(tenantId)
                .orElseGet(() -> {
                    TenantSettings defaultSettings = TenantSettings.builder()
                            .tenantId(tenantId)
                            .allowStaffDiscount(false)
                            .maxDiscountPercentage(new BigDecimal("15.00"))
                            .lowStockAlertThreshold(5)
                            .enableLoyaltyPoints(true)
                            .defaultTaxRate(new BigDecimal("0.00"))
                            .build();
                    return tenantSettingsRepository.save(defaultSettings);
                });

        return mapToSettingsDto(settings);
    }

    @Transactional
    public TenantSettingsDto updateTenantSettings(
            String tenantId,
            TenantSettingsDto dto,
            HttpServletRequest httpRequest
    ) {
        TenantSettings settings = tenantSettingsRepository.findById(tenantId)
                .orElseGet(() -> TenantSettings.builder().tenantId(tenantId).build());

        if (dto.getAllowStaffDiscount() != null) settings.setAllowStaffDiscount(dto.getAllowStaffDiscount());
        if (dto.getMaxDiscountPercentage() != null) settings.setMaxDiscountPercentage(dto.getMaxDiscountPercentage());
        if (dto.getLowStockAlertThreshold() != null) settings.setLowStockAlertThreshold(dto.getLowStockAlertThreshold());
        if (dto.getEnableLoyaltyPoints() != null) settings.setEnableLoyaltyPoints(dto.getEnableLoyaltyPoints());
        if (dto.getDefaultTaxRate() != null) settings.setDefaultTaxRate(dto.getDefaultTaxRate());
        if (dto.getReceiptHeaderMessage() != null) settings.setReceiptHeaderMessage(dto.getReceiptHeaderMessage().trim());
        if (dto.getReceiptFooterMessage() != null) settings.setReceiptFooterMessage(dto.getReceiptFooterMessage().trim());

        settings = tenantSettingsRepository.save(settings);

        auditLogService.logEvent(
                tenantId,
                null,
                "SYSTEM",
                "TENANT_SETTINGS_UPDATED",
                "Shop settings updated for tenant: " + tenantId,
                httpRequest
        );

        return mapToSettingsDto(settings);
    }

    /**
     * Super Admin capability to Activate or Suspend a footwear tenant.
     */
    @Transactional
    public TenantProfileResponse updateTenantStatus(
            String tenantId,
            UpdateTenantStatusRequest request,
            String adminUsername,
            HttpServletRequest httpRequest
    ) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + tenantId));

        String newStatus = request.getStatus().trim().toUpperCase();
        tenant.setStatus(newStatus);
        tenant = tenantRepository.save(tenant);

        // If suspending, revoke all active sessions for this tenant's users
        if ("SUSPENDED".equalsIgnoreCase(newStatus)) {
            var users = userRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
            for (User user : users) {
                refreshTokenRepository.revokeAllForUser(user.getId(), Instant.now());
            }
        }

        String eventType = "SUSPENDED".equalsIgnoreCase(newStatus) ? "TENANT_SUSPENDED" : "TENANT_ACTIVATED";
        auditLogService.logEvent(
                tenantId,
                null,
                adminUsername,
                eventType,
                "Tenant status updated to " + newStatus + ". Reason: " + (request.getReason() != null ? request.getReason() : "None specified"),
                httpRequest
        );

        long staffCount = userRepository.countByTenantId(tenantId);
        return mapToProfileResponse(tenant, staffCount);
    }

    @Transactional(readOnly = true)
    public Page<TenantProfileResponse> listAllTenants(String search, Pageable pageable) {
        Page<Tenant> page;
        if (StringUtils.hasText(search)) {
            String q = search.trim();
            page = tenantRepository.findByNameContainingIgnoreCaseOrSubdomainContainingIgnoreCase(q, q, pageable);
        } else {
            page = tenantRepository.findAll(pageable);
        }

        return page.map(t -> mapToProfileResponse(t, userRepository.countByTenantId(t.getId())));
    }

    @Transactional(readOnly = true)
    public SuperAdminMetricsResponse getPlatformMetrics() {
        long totalTenants = tenantRepository.count();
        long activeTenants = tenantRepository.countByStatus("ACTIVE");
        long suspendedTenants = tenantRepository.countByStatus("SUSPENDED");
        long totalUsers = userRepository.count();

        return SuperAdminMetricsResponse.builder()
                .totalTenants(totalTenants)
                .activeTenants(activeTenants)
                .suspendedTenants(suspendedTenants)
                .totalUsers(totalUsers)
                .build();
    }

    private TenantProfileResponse mapToProfileResponse(Tenant tenant, long totalStaff) {
        return TenantProfileResponse.builder()
                .id(tenant.getId())
                .name(tenant.getName())
                .subdomain(tenant.getSubdomain())
                .status(tenant.getStatus())
                .phone(tenant.getPhone())
                .email(tenant.getEmail())
                .address(tenant.getAddress())
                .city(tenant.getCity())
                .state(tenant.getState())
                .postalCode(tenant.getPostalCode())
                .country(tenant.getCountry())
                .currency(tenant.getCurrency())
                .timezone(tenant.getTimezone())
                .logoUrl(tenant.getLogoUrl())
                .businessRegistrationNo(tenant.getBusinessRegistrationNo())
                .taxNumber(tenant.getTaxNumber())
                .createdAt(tenant.getCreatedAt())
                .updatedAt(tenant.getUpdatedAt())
                .totalStaff(totalStaff)
                .build();
    }

    private TenantSettingsDto mapToSettingsDto(TenantSettings settings) {
        return TenantSettingsDto.builder()
                .tenantId(settings.getTenantId())
                .allowStaffDiscount(settings.getAllowStaffDiscount())
                .maxDiscountPercentage(settings.getMaxDiscountPercentage())
                .lowStockAlertThreshold(settings.getLowStockAlertThreshold())
                .enableLoyaltyPoints(settings.getEnableLoyaltyPoints())
                .defaultTaxRate(settings.getDefaultTaxRate())
                .receiptHeaderMessage(settings.getReceiptHeaderMessage())
                .receiptFooterMessage(settings.getReceiptFooterMessage())
                .updatedAt(settings.getUpdatedAt())
                .build();
    }
}

