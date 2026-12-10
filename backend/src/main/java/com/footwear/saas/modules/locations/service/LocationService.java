package com.footwear.saas.modules.locations.service;

import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.locations.dto.LocationDtos.*;
import com.footwear.saas.modules.locations.entity.Location;
import com.footwear.saas.modules.locations.entity.StaffLocationPermission;
import com.footwear.saas.modules.locations.repository.LocationRepository;
import com.footwear.saas.modules.locations.repository.StaffLocationPermissionRepository;
import com.footwear.saas.modules.reports.cache.CacheDomain;
import com.footwear.saas.modules.reports.cache.ReportCacheInvalidator;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class LocationService {

    private final LocationRepository locationRepository;
    private final StaffLocationPermissionRepository staffLocationPermissionRepository;
    private final UserRepository userRepository;
    private final ReportCacheInvalidator reportCacheInvalidator;

    public LocationService(
            LocationRepository locationRepository,
            StaffLocationPermissionRepository staffLocationPermissionRepository,
            UserRepository userRepository,
            ReportCacheInvalidator reportCacheInvalidator
    ) {
        this.locationRepository = locationRepository;
        this.staffLocationPermissionRepository = staffLocationPermissionRepository;
        this.userRepository = userRepository;
        this.reportCacheInvalidator = reportCacheInvalidator;
    }

    @Transactional
    public Location resolveDefaultStore(String tenantId) {
        return locationRepository.findByTenantIdAndIsDefaultTrue(tenantId)
                .orElseGet(() -> locationRepository.save(Location.builder()
                        .tenantId(tenantId)
                        .code("MAIN")
                        .name("Main Store")
                        .locationType("STORE")
                        .isDefault(true)
                        .isActive(true)
                        .build()));
    }

    @Transactional
    public Long resolveLocationId(String tenantId, Long requestedLocationId) {
        return resolveAndValidateLocationForUser(tenantId, requestedLocationId, currentUserPrincipalOrNull());
    }

    @Transactional
    public Long resolveAndValidateLocationForUser(String tenantId, Long requestedLocationId, UserPrincipal principal) {
        Long effectiveId = enforceStaffLocationScope(tenantId, requestedLocationId, principal);
        if (effectiveId == null) {
            return resolveDefaultStore(tenantId).getId();
        }
        return validateActiveTenantLocation(tenantId, effectiveId);
    }

    @Transactional(readOnly = true)
    public Long resolveOptionalLocationForCurrentUser(String tenantId, Long requestedLocationId) {
        return resolveOptionalLocationForUser(tenantId, requestedLocationId, currentUserPrincipalOrNull());
    }

    @Transactional(readOnly = true)
    public Long resolveOptionalLocationForUser(String tenantId, Long requestedLocationId, UserPrincipal principal) {
        Long effectiveId = enforceStaffLocationScope(tenantId, requestedLocationId, principal);
        if (effectiveId == null) {
            return null;
        }
        return validateActiveTenantLocation(tenantId, effectiveId);
    }

    private Long enforceStaffLocationScope(String tenantId, Long requestedLocationId, UserPrincipal principal) {
        if (principal == null) {
            return requestedLocationId;
        }
        boolean isOwnerOrAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SHOP_OWNER".equals(a.getAuthority()) || "ROLE_SUPER_ADMIN".equals(a.getAuthority()));
        if (isOwnerOrAdmin) {
            return requestedLocationId;
        }
        Long assignedLocationId = resolveAssignedLocationId(tenantId, principal.getId());
        if (assignedLocationId != null) {
            if (requestedLocationId != null && !requestedLocationId.equals(assignedLocationId)) {
                throw new AccessDeniedException("Staff is restricted to assigned location ID: " + assignedLocationId);
            }
            return assignedLocationId;
        }
        return requestedLocationId;
    }

    private Long validateActiveTenantLocation(String tenantId, Long locationId) {
        Location loc = locationRepository.findByIdAndTenantId(locationId, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Location not found for ID: " + locationId));
        if (!Boolean.TRUE.equals(loc.getIsActive())) {
            throw new IllegalStateException("Location is inactive: " + loc.getName());
        }
        return loc.getId();
    }

    private UserPrincipal currentUserPrincipalOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal up) {
            return up;
        }
        return null;
    }

    @Transactional(readOnly = true)
    public List<LocationDto> listLocations(String tenantId) {
        return locationRepository.findByTenantIdOrderByIsDefaultDescIdAsc(tenantId)
                .stream()
                .map(this::mapToDto)
                .toList();
    }

    @Transactional
    public LocationDto createLocation(String tenantId, CreateLocationRequest request) {
        String code = request.getCode().trim().toUpperCase();
        String type = request.getLocationType().trim().toUpperCase();
        if (!"STORE".equals(type) && !"WAREHOUSE".equals(type)) {
            throw new IllegalArgumentException("locationType must be STORE or WAREHOUSE");
        }
        if (locationRepository.existsByTenantIdAndCodeIgnoreCase(tenantId, code)) {
            throw new IllegalArgumentException("Location code already exists: " + code);
        }

        boolean hasDefault = locationRepository.findByTenantIdAndIsDefaultTrue(tenantId).isPresent();
        Location saved = locationRepository.save(Location.builder()
                .tenantId(tenantId)
                .code(code)
                .name(request.getName().trim())
                .locationType(type)
                .address(request.getAddress())
                .city(request.getCity())
                .state(request.getState())
                .isDefault(!hasDefault && "STORE".equals(type))
                .isActive(true)
                .build());

        reportCacheInvalidator.invalidateAfterCommit(tenantId, CacheDomain.LOCATIONS);
        return mapToDto(saved);
    }

    @Transactional(readOnly = true)
    public Long resolveAssignedLocationId(String tenantId, Long userId) {
        List<StaffLocationPermission> perms = staffLocationPermissionRepository.findByTenantIdAndUserId(tenantId, userId);
        if (perms.isEmpty()) {
            return null; // Unrestricted across tenant locations
        }
        return perms.get(0).getLocationId();
    }

    @Transactional(readOnly = true)
    public List<StaffLocationPermissionDto> listStaffLocationPermissions(String tenantId) {
        Map<Long, String> locNames = new java.util.HashMap<>();
        for (Location l : locationRepository.findByTenantIdOrderByIsDefaultDescIdAsc(tenantId)) {
            locNames.put(l.getId(), l.getName());
        }
        Map<Long, String> userNames = new java.util.HashMap<>();
        for (User u : userRepository.findByTenantIdOrderByCreatedAtDesc(tenantId)) {
            userNames.put(u.getId(), u.getUsername());
        }
        return staffLocationPermissionRepository.findByTenantId(tenantId).stream()
                .map(p -> StaffLocationPermissionDto.builder()
                        .userId(p.getUserId())
                        .username(userNames.getOrDefault(p.getUserId(), "user#" + p.getUserId()))
                        .locationId(p.getLocationId())
                        .locationName(locNames.getOrDefault(p.getLocationId(), "Location #" + p.getLocationId()))
                        .canSell(p.getCanSell())
                        .canManageInventory(p.getCanManageInventory())
                        .canViewReports(p.getCanViewReports())
                        .build())
                .toList();
    }

    @Transactional
    public StaffLocationPermissionDto saveStaffLocationPermission(String tenantId, StaffLocationPermissionDto dto) {
        if (dto.getUserId() == null || dto.getLocationId() == null) {
            throw new IllegalArgumentException("userId and locationId are required");
        }
        User user = userRepository.findByIdAndTenantId(dto.getUserId(), tenantId)
                .orElseThrow(() -> new IllegalArgumentException("User not found in tenant: " + dto.getUserId()));
        Location loc = locationRepository.findByIdAndTenantId(dto.getLocationId(), tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Location not found in tenant: " + dto.getLocationId()));

        staffLocationPermissionRepository.deleteByTenantIdAndUserId(tenantId, user.getId());
        staffLocationPermissionRepository.flush();

        StaffLocationPermission saved = staffLocationPermissionRepository.save(StaffLocationPermission.builder()
                .tenantId(tenantId)
                .userId(user.getId())
                .locationId(loc.getId())
                .canSell(dto.getCanSell() != null ? dto.getCanSell() : true)
                .canManageInventory(dto.getCanManageInventory() != null ? dto.getCanManageInventory() : true)
                .canViewReports(dto.getCanViewReports() != null ? dto.getCanViewReports() : true)
                .build());

        reportCacheInvalidator.invalidateAfterCommit(tenantId, CacheDomain.PERMISSIONS, CacheDomain.LOCATIONS);
        return StaffLocationPermissionDto.builder()
                .userId(saved.getUserId())
                .username(user.getUsername())
                .locationId(saved.getLocationId())
                .locationName(loc.getName())
                .canSell(saved.getCanSell())
                .canManageInventory(saved.getCanManageInventory())
                .canViewReports(saved.getCanViewReports())
                .build();
    }

    @Transactional
    public void deleteStaffLocationPermission(String tenantId, Long userId) {
        staffLocationPermissionRepository.deleteByTenantIdAndUserId(tenantId, userId);
        reportCacheInvalidator.invalidateAfterCommit(tenantId, CacheDomain.PERMISSIONS, CacheDomain.LOCATIONS);
    }

    public LocationDto mapToDto(Location loc) {
        return LocationDto.builder()
                .id(loc.getId())
                .tenantId(loc.getTenantId())
                .code(loc.getCode())
                .name(loc.getName())
                .locationType(loc.getLocationType())
                .address(loc.getAddress())
                .city(loc.getCity())
                .state(loc.getState())
                .isDefault(loc.getIsDefault())
                .isActive(loc.getIsActive())
                .createdAt(loc.getCreatedAt())
                .build();
    }
}
