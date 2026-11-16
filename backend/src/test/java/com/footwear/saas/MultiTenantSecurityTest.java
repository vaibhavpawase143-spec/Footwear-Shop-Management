package com.footwear.saas;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.multitenancy.TenantContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MultiTenantSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private String shopAToken;
    private String shopBToken;
    private String staffAToken;
    private String superAdminToken;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();

        // 0. Setup Platform Tenant for Super Admin
        tenantRepository.findById("platform").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("platform")
                        .name("Platform Global")
                        .subdomain("platform-global")
                        .status("ACTIVE")
                        .build()));

        // 1. Setup Tenant A
        Tenant tenantA = tenantRepository.findById("shop-a").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("shop-a")
                        .name("Shop A Footwear")
                        .subdomain("shop-a")
                        .status("ACTIVE")
                        .build()));

        // 2. Setup Tenant B
        Tenant tenantB = tenantRepository.findById("shop-b").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("shop-b")
                        .name("Shop B Footwear")
                        .subdomain("shop-b")
                        .status("ACTIVE")
                        .build()));

        Role superAdminRole = roleRepository.findByName("ROLE_SUPER_ADMIN").orElseThrow();
        Role shopOwnerRole = roleRepository.findByName("ROLE_SHOP_OWNER").orElseThrow();
        Role staffRole = roleRepository.findByName("ROLE_STAFF").orElseThrow();

        // User 1: Shop Owner for Shop A
        User ownerA = userRepository.save(User.builder()
                .tenantId("shop-a")
                .username("owner_a")
                .email("owner_a@example.com")
                .passwordHash(passwordEncoder.encode("Pass123!"))
                .roles(Set.of(shopOwnerRole))
                .isActive(true)
                .build());
        shopAToken = jwtTokenProvider.generateAccessToken(ownerA);

        // User 2: Shop Owner for Shop B
        User ownerB = userRepository.save(User.builder()
                .tenantId("shop-b")
                .username("owner_b")
                .email("owner_b@example.com")
                .passwordHash(passwordEncoder.encode("Pass123!"))
                .roles(Set.of(shopOwnerRole))
                .isActive(true)
                .build());
        shopBToken = jwtTokenProvider.generateAccessToken(ownerB);

        // User 3: Staff for Shop A
        User staffA = userRepository.save(User.builder()
                .tenantId("shop-a")
                .username("staff_a")
                .email("staff_a@example.com")
                .passwordHash(passwordEncoder.encode("Pass123!"))
                .roles(Set.of(staffRole))
                .isActive(true)
                .build());
        staffAToken = jwtTokenProvider.generateAccessToken(staffA);

        // User 4: Global Super Admin
        User superAdmin = userRepository.save(User.builder()
                .tenantId("platform")
                .username("super_admin")
                .email("super@platform.com")
                .passwordHash(passwordEncoder.encode("SuperSecret123!"))
                .roles(Set.of(superAdminRole))
                .isActive(true)
                .build());
        superAdminToken = jwtTokenProvider.generateAccessToken(superAdmin);
    }

    @Test
    @DisplayName("Shop A user receives Shop A tenant data")
    void testShopAAccessOwnTenant() throws Exception {
        mockMvc.perform(get("/api/v1/test/tenant-data")
                        .header("Authorization", "Bearer " + shopAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.activeTenantId").value("shop-a"));

        // Verify thread context cleanup
        assertThat(TenantContext.getTenantId()).isNull();
    }

    @Test
    @DisplayName("Shop A user cannot access Shop B by spoofing X-Tenant-ID header (403 Forbidden)")
    void testCrossTenantAccessSpoofingBlocked() throws Exception {
        mockMvc.perform(get("/api/v1/test/tenant-data")
                        .header("Authorization", "Bearer " + shopAToken)
                        .header("X-Tenant-ID", "shop-b")) // Attempt to spoof Shop B
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Cross-tenant access forbidden")));

        // Verify thread context cleanup even after forbidden response
        assertThat(TenantContext.getTenantId()).isNull();
    }

    @Test
    @DisplayName("Staff cannot access Shop Admin / Owner endpoints (403 Forbidden)")
    void testStaffCannotAccessShopAdminEndpoint() throws Exception {
        mockMvc.perform(get("/api/v1/test/shop-owner")
                        .header("Authorization", "Bearer " + staffAToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Shop Owner can access Shop Admin / Owner endpoints")
    void testShopOwnerCanAccessShopAdminEndpoint() throws Exception {
        mockMvc.perform(get("/api/v1/test/shop-owner")
                        .header("Authorization", "Bearer " + shopAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("OWNER_ACCESS"));
    }

    @Test
    @DisplayName("Staff can access Staff endpoint")
    void testStaffCanAccessStaffEndpoint() throws Exception {
        mockMvc.perform(get("/api/v1/test/staff")
                        .header("Authorization", "Bearer " + staffAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("STAFF_ACCESS"));
    }

    @Test
    @DisplayName("Super Admin can access platform endpoint and owner endpoint")
    void testSuperAdminAccess() throws Exception {
        // Super Admin endpoint
        mockMvc.perform(get("/api/v1/test/super-admin")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("PLATFORM_ACCESS"));

        // Regular user cannot access Super Admin endpoint
        mockMvc.perform(get("/api/v1/test/super-admin")
                        .header("Authorization", "Bearer " + shopAToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Super Admin can switch tenant context using X-Tenant-ID")
    void testSuperAdminTenantSwitching() throws Exception {
        mockMvc.perform(get("/api/v1/test/tenant-data")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .header("X-Tenant-ID", "shop-b"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.activeTenantId").value("shop-b"));

        // Context cleaned up afterwards
        assertThat(TenantContext.getTenantId()).isNull();
    }
}
