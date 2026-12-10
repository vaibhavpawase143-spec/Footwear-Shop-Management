package com.footwear.saas;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.auth.dto.LoginRequest;
import com.footwear.saas.modules.auth.dto.LogoutRequest;
import com.footwear.saas.modules.auth.dto.RefreshTokenRequest;
import com.footwear.saas.modules.auth.dto.RegisterRequest;
import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.AuditLogRepository;
import com.footwear.saas.modules.auth.repository.RefreshTokenRepository;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @BeforeEach
    void setUp() {
        refreshTokenRepository.deleteAll();
        List<User> demoUsers = userRepository.findByTenantIdOrderByCreatedAtDesc("tenant-demo");
        userRepository.deleteAll(demoUsers);

        // Ensure default tenant exists
        if (!tenantRepository.existsById("tenant-demo")) {
            tenantRepository.save(Tenant.builder()
                    .id("tenant-demo")
                    .name("Demo Footwear Store")
                    .subdomain("demo-store")
                    .status("ACTIVE")
                    .build());
        }
    }

    @Test
    @DisplayName("Should register new user and issue JWT token pair")
    void testRegisterSuccess() throws Exception {
        RegisterRequest request = RegisterRequest.builder()
                .tenantId("tenant-demo")
                .username("john_retail")
                .email("john@example.com")
                .password("StrongPassword123!")
                .firstName("John")
                .lastName("Doe")
                .role("ROLE_SHOP_OWNER")
                .build();

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.data.user.username").value("john_retail"))
                .andExpect(jsonPath("$.data.user.tenantId").value("tenant-demo"));

        // Verify audit log
        var logs = auditLogRepository.findByTenantIdOrderByCreatedAtDesc("tenant-demo");
        assertThat(logs).anyMatch(l -> "USER_REGISTERED".equals(l.getEventType()));
    }

    @Test
    @DisplayName("Should reject registration with duplicate username in same tenant")
    void testRegisterDuplicateUsername() throws Exception {
        RegisterRequest request = RegisterRequest.builder()
                .tenantId("tenant-demo")
                .username("unique_user")
                .email("unique1@example.com")
                .password("StrongPassword123!")
                .build();

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        RegisterRequest duplicate = RegisterRequest.builder()
                .tenantId("tenant-demo")
                .username("unique_user")
                .email("unique2@example.com")
                .password("StrongPassword123!")
                .build();

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicate)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("Should login successfully with valid credentials and reject invalid password")
    void testLoginValidAndInvalid() throws Exception {
        // Register user
        RegisterRequest registerReq = RegisterRequest.builder()
                .tenantId("tenant-demo")
                .username("alice_owner")
                .email("alice@example.com")
                .password("CorrectPassword123!")
                .build();

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated());

        // Valid Login
        LoginRequest validLogin = LoginRequest.builder()
                .tenantId("tenant-demo")
                .usernameOrEmail("alice_owner")
                .password("CorrectPassword123!")
                .build();

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validLogin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty());

        // Invalid Password
        LoginRequest invalidLogin = LoginRequest.builder()
                .tenantId("tenant-demo")
                .usernameOrEmail("alice_owner")
                .password("WrongPassword999!")
                .build();

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidLogin)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));

        // Verify failed login was audited
        var logs = auditLogRepository.findByTenantIdOrderByCreatedAtDesc("tenant-demo");
        assertThat(logs).anyMatch(l -> "LOGIN_FAILED".equals(l.getEventType()));
    }

    @Test
    @DisplayName("Should reject request when access token is expired")
    void testExpiredAccessToken() throws Exception {
        // Build expired JWT token directly using test secret
        var key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        Date past = new Date(System.currentTimeMillis() - 60000); // 1 minute ago
        Date pastExpiry = new Date(System.currentTimeMillis() - 30000);

        String expiredToken = Jwts.builder()
                .subject("expired_user")
                .claim("tenantId", "tenant-demo")
                .claim("roles", List.of("ROLE_SHOP_OWNER"))
                .issuedAt(past)
                .expiration(pastExpiry)
                .signWith(key)
                .compact();

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should rotate refresh token and detect reuse attack")
    void testRefreshTokenRotationAndReuseDetection() throws Exception {
        // 1. Register user
        RegisterRequest registerReq = RegisterRequest.builder()
                .tenantId("tenant-demo")
                .username("bob_staff")
                .email("bob@example.com")
                .password("SecurePass123!")
                .role("ROLE_STAFF")
                .build();

        MvcResult regResult = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated())
                .andReturn();

        String rawJson = regResult.getResponse().getContentAsString();
        String initialRefreshToken = objectMapper.readTree(rawJson).path("data").path("refreshToken").asText();

        // 2. Refresh token rotation: Call /refresh with initial token
        RefreshTokenRequest refreshReq = RefreshTokenRequest.builder()
                .refreshToken(initialRefreshToken)
                .build();

        MvcResult refreshResult = mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(refreshReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andReturn();

        String newRefreshToken = objectMapper.readTree(refreshResult.getResponse().getContentAsString())
                .path("data").path("refreshToken").asText();
        assertThat(newRefreshToken).isNotEqualTo(initialRefreshToken);

        // 3. REUSE DETECTION: Re-submit the already-rotated initial refresh token
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(refreshReq)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("revoked or reused")));

        // 4. Verify that token family was invalidated: Even newRefreshToken is now revoked!
        RefreshTokenRequest newRefreshReq = RefreshTokenRequest.builder()
                .refreshToken(newRefreshToken)
                .build();

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(newRefreshReq)))
                .andExpect(status().isUnauthorized());

        // Verify audit log captured reuse detection
        var logs = auditLogRepository.findByTenantIdOrderByCreatedAtDesc("tenant-demo");
        assertThat(logs).anyMatch(l -> "TOKEN_REUSE_DETECTED".equals(l.getEventType()));
    }

    @Test
    @DisplayName("Should revoke refresh token on logout and prevent further refreshes")
    void testLogoutRevocation() throws Exception {
        RegisterRequest registerReq = RegisterRequest.builder()
                .tenantId("tenant-demo")
                .username("carol_logout")
                .email("carol@example.com")
                .password("SecurePass123!")
                .build();

        MvcResult regResult = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated())
                .andReturn();

        String refreshToken = objectMapper.readTree(regResult.getResponse().getContentAsString())
                .path("data").path("refreshToken").asText();

        // Logout
        LogoutRequest logoutReq = LogoutRequest.builder()
                .refreshToken(refreshToken)
                .build();

        mockMvc.perform(post("/api/v1/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(logoutReq)))
                .andExpect(status().isOk());

        // Subsequent refresh must be rejected
        RefreshTokenRequest refreshReq = RefreshTokenRequest.builder()
                .refreshToken(refreshToken)
                .build();

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(refreshReq)))
                .andExpect(status().isUnauthorized());
    }
}
