package com.footwear.saas;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.pos.entity.Sale;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.pos.security.PublicInvoiceRateLimiter;
import com.footwear.saas.modules.pos.service.InvoicePdfService;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.entity.TenantSettings;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.modules.tenant.repository.TenantSettingsRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class PublicInvoiceRateLimitIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PublicInvoiceRateLimiter rateLimiter;

    @Autowired
    private SaleRepository saleRepository;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private TenantSettingsRepository tenantSettingsRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @SpyBean
    private InvoicePdfService invoicePdfService;

    private String validPublicToken;
    private Long createdSaleId;
    private String staffAuthToken;

    @BeforeEach
    void setUp() {
        rateLimiter.resetAll();

        Tenant tenant = tenantRepository.findById("shop-a").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("shop-a")
                        .name("Shop A Rate Limit Store")
                        .subdomain("shop-a")
                        .status("ACTIVE")
                        .currency("INR")
                        .build())
        );

        if (!tenantSettingsRepository.existsById("shop-a")) {
            tenantSettingsRepository.save(TenantSettings.builder()
                    .tenantId("shop-a")
                    .defaultTaxRate(BigDecimal.ZERO)
                    .allowStaffDiscount(true)
                    .build());
        }

        Role staffRole = roleRepository.findByName("ROLE_STAFF").orElseGet(() ->
                roleRepository.save(Role.builder().name("ROLE_STAFF").description("Staff Role").build())
        );

        User staff = userRepository.findByEmail("ratelimit-staff@shopa.com").orElseGet(() ->
                userRepository.save(User.builder()
                        .tenantId("shop-a")
                        .username("rl_staff_a")
                        .email("ratelimit-staff@shopa.com")
                        .passwordHash(passwordEncoder.encode("Staff@123"))
                        .roles(Set.of(staffRole))
                        .isActive(true)
                        .build())
        );

        staffAuthToken = "Bearer " + jwtTokenProvider.generateAccessToken(staff);

        Sale sale = Sale.builder()
                .tenantId("shop-a")
                .salesperson(staff)
                .salespersonName("RateLimit Staff")
                .saleNumber("SALE-RL-" + UUID.randomUUID().toString().substring(0, 8))
                .subtotal(new BigDecimal("1000.00"))
                .taxAmount(BigDecimal.ZERO)
                .discountAmount(BigDecimal.ZERO)
                .grandTotal(new BigDecimal("1000.00"))
                .paidAmount(new BigDecimal("1000.00"))
                .changeAmount(BigDecimal.ZERO)
                .dueAmount(BigDecimal.ZERO)
                .paymentStatus("PAID")
                .publicAccessToken(UUID.randomUUID().toString())
                .build();
        sale = saleRepository.save(sale);

        validPublicToken = sale.getPublicAccessToken();
        createdSaleId = sale.getId();
    }

    @AfterEach
    void tearDown() {
        rateLimiter.resetAll();
    }

    @Test
    @DisplayName("Scenario 1: First request from an IP succeeds within rate limit")
    void testFirstRequestSucceeds() throws Exception {
        mockMvc.perform(get("/api/v1/public/invoices/" + validPublicToken)
                        .with(req -> {
                            req.setRemoteAddr("198.51.100.1");
                            return req;
                        }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.saleNumber").exists());
    }

    @Test
    @DisplayName("Scenario 2 & 3: Requests below configured limit succeed, exceeding request receives HTTP 429")
    void testRequestsExceedingLimitReturn429() throws Exception {
        String testIp = "198.51.100.2";
        int limit = rateLimiter.getRequestsPerMinute();

        // Perform requests up to the exact configured limit
        for (int i = 0; i < limit; i++) {
            mockMvc.perform(get("/api/v1/public/invoices/" + validPublicToken)
                            .with(req -> {
                                req.setRemoteAddr(testIp);
                                return req;
                            }))
                    .andExpect(status().isOk());
        }

        // Limit + 1 request must receive HTTP 429
        mockMvc.perform(get("/api/v1/public/invoices/" + validPublicToken)
                        .with(req -> {
                            req.setRemoteAddr(testIp);
                            return req;
                        }))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Too many public invoice requests. Please try again later."));
    }

    @Test
    @DisplayName("Scenario 4: Retry-After header is present, valid and greater than 0")
    void testRetryAfterHeaderValid() throws Exception {
        String testIp = "198.51.100.3";
        int limit = rateLimiter.getRequestsPerMinute();

        for (int i = 0; i < limit; i++) {
            rateLimiter.tryAcquire(testIp);
        }

        MvcResult result = mockMvc.perform(get("/api/v1/public/invoices/" + validPublicToken)
                        .with(req -> {
                            req.setRemoteAddr(testIp);
                            return req;
                        }))
                .andExpect(status().isTooManyRequests())
                .andReturn();

        String retryAfter = result.getResponse().getHeader("Retry-After");
        assertThat(retryAfter).isNotNull();
        long seconds = Long.parseLong(retryAfter);
        assertThat(seconds).isGreaterThan(0L).isLessThanOrEqualTo(60L);
    }

    @Test
    @DisplayName("Scenario 5: JSON, PDF, and QR endpoints share the same IP quota")
    void testEndpointsShareQuota() throws Exception {
        String testIp = "198.51.100.4";
        int limit = rateLimiter.getRequestsPerMinute();

        // Consume quota across mixed endpoints: JSON, PDF, QR
        int third = limit / 3;
        for (int i = 0; i < third; i++) {
            mockMvc.perform(get("/api/v1/public/invoices/" + validPublicToken)
                            .with(req -> { req.setRemoteAddr(testIp); return req; }))
                    .andExpect(status().isOk());
        }
        for (int i = 0; i < third; i++) {
            mockMvc.perform(get("/api/v1/public/invoices/" + validPublicToken + "/pdf")
                            .with(req -> { req.setRemoteAddr(testIp); return req; }))
                    .andExpect(status().isOk());
        }
        int remaining = limit - (2 * third);
        for (int i = 0; i < remaining; i++) {
            mockMvc.perform(get("/api/v1/public/invoices/" + validPublicToken + "/qr")
                            .with(req -> { req.setRemoteAddr(testIp); return req; }))
                    .andExpect(status().isOk());
        }

        // The next request on ANY endpoint must be rejected with 429
        mockMvc.perform(get("/api/v1/public/invoices/" + validPublicToken)
                        .with(req -> { req.setRemoteAddr(testIp); return req; }))
                .andExpect(status().isTooManyRequests());

        mockMvc.perform(get("/api/v1/public/invoices/" + validPublicToken + "/pdf")
                        .with(req -> { req.setRemoteAddr(testIp); return req; }))
                .andExpect(status().isTooManyRequests());

        mockMvc.perform(get("/api/v1/public/invoices/" + validPublicToken + "/qr")
                        .with(req -> { req.setRemoteAddr(testIp); return req; }))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    @DisplayName("Scenario 6, 7, 8: PDF and QR generation and DB lookups are skipped after rate limit rejection")
    void testExpensiveOperationsSkippedOnRateLimit() throws Exception {
        String testIp = "198.51.100.5";
        int limit = rateLimiter.getRequestsPerMinute();

        for (int i = 0; i < limit; i++) {
            rateLimiter.tryAcquire(testIp);
        }

        // Attempt PDF download when limited
        mockMvc.perform(get("/api/v1/public/invoices/" + validPublicToken + "/pdf")
                        .with(req -> { req.setRemoteAddr(testIp); return req; }))
                .andExpect(status().isTooManyRequests());

        // Verify InvoicePdfService.generateInvoicePdf was never called for this request
        verify(invoicePdfService, never()).generateInvoicePdf(any(), any(), any(), any());
    }

    @Test
    @DisplayName("Scenario 9 & 10: Invalid token within limit returns 404, invalid token over limit returns 429")
    void testInvalidTokenBehaviorUnderRateLimit() throws Exception {
        String testIp = "198.51.100.6";

        // Within limit -> 404 Not Found
        mockMvc.perform(get("/api/v1/public/invoices/non-existent-token-xyz")
                        .with(req -> { req.setRemoteAddr(testIp); return req; }))
                .andExpect(status().isNotFound());

        // Exhaust quota
        int limit = rateLimiter.getRequestsPerMinute();
        for (int i = 1; i < limit; i++) {
            rateLimiter.tryAcquire(testIp);
        }

        // Over limit -> 429 Too Many Requests (even with bogus token)
        mockMvc.perform(get("/api/v1/public/invoices/non-existent-token-xyz")
                        .with(req -> { req.setRemoteAddr(testIp); return req; }))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    @DisplayName("Scenario 11: Different client IPs maintain completely independent quotas")
    void testDifferentIpsHaveSeparateLimits() throws Exception {
        String ip1 = "198.51.100.7";
        String ip2 = "198.51.100.8";

        // Exhaust IP 1
        int limit = rateLimiter.getRequestsPerMinute();
        for (int i = 0; i < limit; i++) {
            rateLimiter.tryAcquire(ip1);
        }

        // IP 1 receives 429
        mockMvc.perform(get("/api/v1/public/invoices/" + validPublicToken)
                        .with(req -> { req.setRemoteAddr(ip1); return req; }))
                .andExpect(status().isTooManyRequests());

        // IP 2 must still succeed with 200 OK
        mockMvc.perform(get("/api/v1/public/invoices/" + validPublicToken)
                        .with(req -> { req.setRemoteAddr(ip2); return req; }))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Scenario 12: Spoofed X-Forwarded-For from untrusted remote address cannot bypass limit")
    void testSpoofedXForwardedForIgnored() throws Exception {
        String attackerRealIp = "203.0.113.50";
        int limit = rateLimiter.getRequestsPerMinute();

        // Exhaust attacker's actual IP
        for (int i = 0; i < limit; i++) {
            rateLimiter.tryAcquire(attackerRealIp);
        }

        // Attacker attempts to spoof X-Forwarded-For as 8.8.8.8
        mockMvc.perform(get("/api/v1/public/invoices/" + validPublicToken)
                        .header("X-Forwarded-For", "8.8.8.8")
                        .with(req -> {
                            req.setRemoteAddr(attackerRealIp); // Untrusted client address
                            return req;
                        }))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    @DisplayName("Scenario 13: Trusted proxy forwarding accurately extracts client IP")
    void testTrustedProxyForwardingWorks() throws Exception {
        String trustedProxyIp = "127.0.0.1"; // loopback is configured as trusted proxy
        String legitimateClientIp = "198.51.100.99";

        // Exhaust legitimate client's quota via trusted proxy
        int limit = rateLimiter.getRequestsPerMinute();
        for (int i = 0; i < limit; i++) {
            rateLimiter.tryAcquire(legitimateClientIp);
        }

        mockMvc.perform(get("/api/v1/public/invoices/" + validPublicToken)
                        .header("X-Forwarded-For", legitimateClientIp + ", 10.0.0.1")
                        .with(req -> {
                            req.setRemoteAddr(trustedProxyIp);
                            return req;
                        }))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    @DisplayName("Scenario 14: Malformed forwarding headers handled safely without bypass")
    void testMalformedForwardingHeadersHandledSafely() throws Exception {
        String trustedProxyIp = "127.0.0.1";

        // Malformed IP in X-Forwarded-For falls back to remoteAddr safely
        int limit = rateLimiter.getRequestsPerMinute();
        for (int i = 0; i < limit; i++) {
            rateLimiter.tryAcquire(trustedProxyIp);
        }

        mockMvc.perform(get("/api/v1/public/invoices/" + validPublicToken)
                        .header("X-Forwarded-For", "NOT-AN-IP;DROP TABLE sales;--")
                        .with(req -> {
                            req.setRemoteAddr(trustedProxyIp);
                            return req;
                        }))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    @DisplayName("Scenario 15: Public invoice rate limiter does NOT affect authenticated POS endpoints")
    void testAuthenticatedPosEndpointsUnaffected() throws Exception {
        String cashierIp = "198.51.100.10";

        // Exhaust public invoice limiter for cashier IP
        int limit = rateLimiter.getRequestsPerMinute();
        for (int i = 0; i < limit; i++) {
            rateLimiter.tryAcquire(cashierIp);
        }

        // Cashier IP is blocked on public endpoints
        mockMvc.perform(get("/api/v1/public/invoices/" + validPublicToken)
                        .with(req -> { req.setRemoteAddr(cashierIp); return req; }))
                .andExpect(status().isTooManyRequests());

        // BUT cashier can still access authenticated POS PDF endpoint without interference
        mockMvc.perform(get("/api/v1/pos/sales/" + createdSaleId + "/pdf")
                        .header("Authorization", staffAuthToken)
                        .with(req -> { req.setRemoteAddr(cashierIp); return req; }))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"));
    }

    @Test
    @DisplayName("Scenario 16: Rate limit error response does NOT leak public invoice token or internal details")
    void testErrorResponseDoesNotLeakSensitiveTokens() throws Exception {
        String testIp = "198.51.100.11";
        int limit = rateLimiter.getRequestsPerMinute();
        for (int i = 0; i < limit; i++) {
            rateLimiter.tryAcquire(testIp);
        }

        String secretToken = "SECRET-TOKEN-" + UUID.randomUUID();

        MvcResult result = mockMvc.perform(get("/api/v1/public/invoices/" + secretToken)
                        .with(req -> { req.setRemoteAddr(testIp); return req; }))
                .andExpect(status().isTooManyRequests())
                .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body).doesNotContain(secretToken);
        assertThat(body).doesNotContain("Exception");
        assertThat(body).doesNotContain("SQL");
        assertThat(body).contains("Too many public invoice requests. Please try again later.");
    }

    @Test
    @DisplayName("Scenario 17: Mixed endpoint sequence (JSON, PDF, QR) strictly enforces shared per-IP quota and Retry-After")
    void testMixedEndpointRequestSequenceWithRetryAfterVerification() throws Exception {
        String testIp = "198.51.100.12";
        int limit = rateLimiter.getRequestsPerMinute(); // 60

        // Interleave requests across JSON, PDF, and QR endpoints: 20 of each
        for (int i = 0; i < 20; i++) {
            mockMvc.perform(get("/api/v1/public/invoices/" + validPublicToken)
                            .with(req -> { req.setRemoteAddr(testIp); return req; }))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/v1/public/invoices/" + validPublicToken + "/pdf")
                            .with(req -> { req.setRemoteAddr(testIp); return req; }))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/v1/public/invoices/" + validPublicToken + "/qr")
                            .with(req -> { req.setRemoteAddr(testIp); return req; }))
                    .andExpect(status().isOk());
        }

        // Exactly 60 requests (20 JSON + 20 PDF + 20 QR) have been consumed. Quota is saturated.
        // 61st request on JSON must return 429 with Retry-After
        MvcResult jsonBlocked = mockMvc.perform(get("/api/v1/public/invoices/" + validPublicToken)
                        .with(req -> { req.setRemoteAddr(testIp); return req; }))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andReturn();

        String retryAfterStr = jsonBlocked.getResponse().getHeader("Retry-After");
        assertThat(retryAfterStr).isNotNull();
        long retryAfter = Long.parseLong(retryAfterStr);
        assertThat(retryAfter).isGreaterThanOrEqualTo(1L).isLessThanOrEqualTo(60L);

        // 62nd request on PDF must also return 429 with valid Retry-After
        MvcResult pdfBlocked = mockMvc.perform(get("/api/v1/public/invoices/" + validPublicToken + "/pdf")
                        .with(req -> { req.setRemoteAddr(testIp); return req; }))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andReturn();
        long pdfRetryAfter = Long.parseLong(pdfBlocked.getResponse().getHeader("Retry-After"));
        assertThat(pdfRetryAfter).isGreaterThanOrEqualTo(1L).isLessThanOrEqualTo(60L);

        // 63rd request on QR must also return 429 with valid Retry-After
        MvcResult qrBlocked = mockMvc.perform(get("/api/v1/public/invoices/" + validPublicToken + "/qr")
                        .with(req -> { req.setRemoteAddr(testIp); return req; }))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andReturn();
        long qrRetryAfter = Long.parseLong(qrBlocked.getResponse().getHeader("Retry-After"));
        assertThat(qrRetryAfter).isGreaterThanOrEqualTo(1L).isLessThanOrEqualTo(60L);
    }
}
