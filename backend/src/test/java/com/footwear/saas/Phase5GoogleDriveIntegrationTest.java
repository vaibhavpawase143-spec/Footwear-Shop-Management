package com.footwear.saas;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.backup.cloud.GoogleDriveClient;
import com.footwear.saas.modules.backup.cloud.GoogleDriveProperties;
import com.footwear.saas.modules.backup.dto.BackupRecordDto;
import com.footwear.saas.modules.backup.dto.CreateBackupRequestDto;
import com.footwear.saas.modules.backup.entity.BackupPricingPlan;
import com.footwear.saas.modules.backup.entity.BackupRecord;
import com.footwear.saas.modules.backup.entity.BackupSubscription;
import com.footwear.saas.modules.backup.repository.BackupPricingPlanRepository;
import com.footwear.saas.modules.backup.repository.BackupRecordRepository;
import com.footwear.saas.modules.backup.repository.BackupRestoreLogRepository;
import com.footwear.saas.modules.backup.repository.BackupSubscriptionRepository;
import com.footwear.saas.modules.backup.service.BackupEntitlementService;
import com.footwear.saas.modules.backup.service.BackupExecutionService;
import com.footwear.saas.modules.backup.service.BackupRestoreService;
import com.footwear.saas.modules.backup.service.BackupStorageService;
import com.footwear.saas.modules.catalog.entity.Brand;
import com.footwear.saas.modules.catalog.repository.BrandRepository;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.multitenancy.TenantContext;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
public class Phase5GoogleDriveIntegrationTest {

    private static HttpServer mockServer;
    private static int mockPort;
    private static final AtomicInteger tokenCallCount = new AtomicInteger(0);
    private static final AtomicInteger uploadCallCount = new AtomicInteger(0);
    private static final AtomicInteger downloadCallCount = new AtomicInteger(0);
    private static final AtomicInteger deleteCallCount = new AtomicInteger(0);
    private static byte[] lastUploadedData;

    @Autowired
    private GoogleDriveProperties properties;

    @Autowired
    private GoogleDriveClient googleDriveClient;

    @Autowired
    private BackupStorageService storageService;

    @Autowired
    private BackupExecutionService backupExecutionService;

    @Autowired
    private BackupRestoreService backupRestoreService;

    @Autowired
    private BackupEntitlementService entitlementService;

    @Autowired
    private BackupPricingPlanRepository planRepository;

    @Autowired
    private BackupSubscriptionRepository subscriptionRepository;

    @Autowired
    private BackupRecordRepository backupRecordRepository;

    @Autowired
    private BackupRestoreLogRepository restoreLogRepository;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private BrandRepository brandRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private String tenantId;
    private static final String USERNAME = "cloud_backup_user";
    private BackupPricingPlan proPlan;

    @BeforeAll
    static void startMockServer() throws Exception {
        mockServer = HttpServer.create(new InetSocketAddress(0), 0);
        mockPort = mockServer.getAddress().getPort();

        // 1. OAuth2 Token endpoint
        mockServer.createContext("/token", exchange -> {
            tokenCallCount.incrementAndGet();
            if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                String response = "{\"access_token\": \"mock_access_token_gdrive_999\", \"expires_in\": 3600, \"token_type\": \"Bearer\"}";
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, response.length());
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(response.getBytes(StandardCharsets.UTF_8));
                }
            } else {
                exchange.sendResponseHeaders(405, -1);
            }
        });

        // 2. Multipart Upload endpoint
        mockServer.createContext("/upload", exchange -> {
            uploadCallCount.incrementAndGet();
            String auth = exchange.getRequestHeaders().getFirst("Authorization");
            if (!"Bearer mock_access_token_gdrive_999".equals(auth)) {
                exchange.sendResponseHeaders(401, -1);
                return;
            }

            try (InputStream is = exchange.getRequestBody()) {
                lastUploadedData = is.readAllBytes();
            }

            String response = "{\"id\": \"gdrive_file_id_test_456\", \"name\": \"backup.enc\"}";
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length());
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(response.getBytes(StandardCharsets.UTF_8));
            }
        });

        // 3. Drive File API (download / delete)
        mockServer.createContext("/drive", exchange -> {
            String path = exchange.getRequestURI().getPath();
            String method = exchange.getRequestMethod();
            String auth = exchange.getRequestHeaders().getFirst("Authorization");

            if (!"Bearer mock_access_token_gdrive_999".equals(auth)) {
                exchange.sendResponseHeaders(401, -1);
                return;
            }

            if ("GET".equalsIgnoreCase(method)) {
                downloadCallCount.incrementAndGet();
                byte[] content = (lastUploadedData != null) ? lastUploadedData : "simulated-payload".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/octet-stream");
                exchange.sendResponseHeaders(200, content.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(content);
                }
            } else if ("DELETE".equalsIgnoreCase(method)) {
                deleteCallCount.incrementAndGet();
                exchange.sendResponseHeaders(204, -1);
            } else {
                exchange.sendResponseHeaders(405, -1);
            }
        });

        mockServer.start();
    }

    @AfterAll
    static void stopMockServer() {
        if (mockServer != null) {
            mockServer.stop(0);
        }
    }

    @BeforeEach
    void setUp() {
        tenantId = "p5-src-" + UUID.randomUUID().toString().substring(0, 8);
        TenantContext.setTenantId(tenantId);

        // Configure properties to point to our mock server
        properties.setEnabled(true);
        properties.setClientId("test-client-id");
        properties.setClientSecret("test-client-secret");
        properties.setRefreshToken("test-refresh-token");
        properties.setFolderId("test-folder-id");
        properties.setTokenUri("http://localhost:" + mockPort + "/token");
        properties.setUploadUri("http://localhost:" + mockPort + "/upload");
        properties.setApiUri("http://localhost:" + mockPort + "/drive");

        ReflectionTestUtils.setField(storageService, "googleDriveEnabled", true);

        // Provision Tenant
        Tenant tenant = Tenant.builder()
                .id(tenantId)
                .name("Cloud Backup Test Tenant " + tenantId)
                .subdomain("bkp-cloud-" + UUID.randomUUID().toString().substring(0, 8))
                .status("ACTIVE")
                .build();
        tenantRepository.save(tenant);

        // Provision Admin User
        Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").build()));

        User admin = User.builder()
                .tenantId(tenantId)
                .username(USERNAME)
                .email(tenantId + "@test.com")
                .passwordHash("$2a$12$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy")
                .roles(Set.of(ownerRole))
                .isActive(true)
                .build();
        userRepository.save(admin);

        // Provision Plan & Active Subscription
        proPlan = planRepository.findByPlanCode("PRO")
                .orElseGet(() -> planRepository.save(BackupPricingPlan.builder()
                        .planCode("PRO")
                        .planName("Pro Plan")
                        .priceInr(BigDecimal.valueOf(999))
                        .billingCycle("MONTHLY")
                        .storageLimitBytes(104857600L)
                        .freeRestoresCount(5)
                        .build()));

        entitlementService.activateSubscription(tenantId, proPlan);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("P5.1 - Google Drive Configuration & OAuth2 Token Refresh Verification")
    void testGoogleDriveConfigurationAndTokenRefresh() throws Exception {
        assertThat(googleDriveClient.isConfigured()).isTrue();

        int initialTokens = tokenCallCount.get();
        String token1 = googleDriveClient.getAccessToken();
        assertThat(token1).isEqualTo("mock_access_token_gdrive_999");
        assertThat(tokenCallCount.get()).isEqualTo(initialTokens + 1);

        // Second call should return cached token without invoking HTTP endpoint again
        String token2 = googleDriveClient.getAccessToken();
        assertThat(token2).isEqualTo(token1);
        assertThat(tokenCallCount.get()).isEqualTo(initialTokens + 1);
    }

    @Test
    @DisplayName("P5.2 - Google Drive Multipart Upload and Cloud File ID Generation")
    void testMultipartUploadToGoogleDrive() throws Exception {
        byte[] payload = "encrypted-database-archive-bytes-xyz".getBytes(StandardCharsets.UTF_8);
        String fileName = "backup_" + tenantId + ".enc";

        int initialUploads = uploadCallCount.get();
        String cloudStorageRef = googleDriveClient.uploadFile(tenantId, fileName, payload, "application/octet-stream");

        assertThat(cloudStorageRef).isEqualTo("GDRIVE:gdrive_file_id_test_456");
        assertThat(uploadCallCount.get()).isEqualTo(initialUploads + 1);

        // Verify request payload contained boundary and metadata
        assertThat(lastUploadedData).isNotNull();
        String bodyString = new String(lastUploadedData, StandardCharsets.UTF_8);
        assertThat(bodyString).contains("GoogleDriveMultipartBoundary");
        assertThat(bodyString).contains("test-folder-id");
        assertThat(bodyString).contains(fileName);
        assertThat(bodyString).contains("encrypted-database-archive-bytes-xyz");
    }

    @Test
    @DisplayName("P5.3 - Storage Service Cloud Upload & Local Missing Download Fallback")
    void testBackupStorageServiceCloudFallback() throws Exception {
        byte[] rawBytes = "sample-backup-content-for-cloud-fallback".getBytes(StandardCharsets.UTF_8);
        String fileName = "fallback_test_" + tenantId + ".enc";

        // Store backup through storage service
        String storageRef = storageService.storeBackup(tenantId, fileName, rawBytes);
        assertThat(storageRef).isEqualTo("GDRIVE:gdrive_file_id_test_456");

        // Force delete local file from disk to simulate local corruption or node transfer
        Path baseDir = Paths.get("data", "backups", "tenant_" + tenantId, fileName);
        Files.deleteIfExists(baseDir);

        // Retrieve backup - should seamlessly fall back to Google Drive API download
        int initialDownloads = downloadCallCount.get();
        byte[] retrievedBytes = storageService.retrieveBackup(tenantId, storageRef, fileName);

        assertThat(retrievedBytes).isNotNull();
        assertThat(downloadCallCount.get()).isEqualTo(initialDownloads + 1);
    }

    @Test
    @DisplayName("P5.4 - Cloud File Deletion Lifecycle")
    void testCloudFileDeletion() {
        int initialDeletes = deleteCallCount.get();
        boolean deleted = googleDriveClient.deleteFile("gdrive_file_id_test_456");

        assertThat(deleted).isTrue();
        assertThat(deleteCallCount.get()).isEqualTo(initialDeletes + 1);

        // Test through storageService.deleteBackupFile with cloud reference
        boolean storageDeleted = storageService.deleteBackupFile(tenantId, "GDRIVE:gdrive_file_id_test_456", "non_existent.enc");
        assertThat(storageDeleted).isTrue();
        assertThat(deleteCallCount.get()).isEqualTo(initialDeletes + 2);
    }

    @Test
    @DisplayName("P5.5 - End-to-End Backup Lifecycle with Cloud Dispatch and Entitlement Tracking")
    void testEndToEndCloudBackupLifecycle() throws Exception {
        // Seed catalog item
        brandRepository.save(Brand.builder()
                .tenantId(tenantId)
                .name("Cloud Walker")
                .code("CW_" + tenantId)
                .isActive(true)
                .build());

        CreateBackupRequestDto bkpRequest = CreateBackupRequestDto.builder()
                .backupType("FULL")
                .dataCategories(List.of("CATALOG"))
                .build();

        // 1. Create Backup
        BackupRecordDto backupDto = backupExecutionService.createBackup(tenantId, USERNAME, bkpRequest, "FULL");
        assertThat(backupDto).isNotNull();
        assertThat(backupDto.getIsCloud()).isTrue();

        // Verify database entity contains GDRIVE: file id
        BackupRecord record = backupRecordRepository.findByIdAndTenantId(backupDto.getId(), tenantId).orElseThrow();
        assertThat(record.getGoogleDriveFileId()).isEqualTo("GDRIVE:gdrive_file_id_test_456");
        assertThat(record.getFileSizeBytes()).isGreaterThan(0L);

        // Verify storage used was updated in entitlement
        BackupSubscription sub = subscriptionRepository.findByTenantId(tenantId).orElseThrow();
        assertThat(sub.getStorageUsedBytes()).isGreaterThan(0L);

        // 2. Delete the backup
        backupExecutionService.deleteBackup(tenantId, record.getId());

        // Verify record is removed and entitlement storage reclaimed
        assertThat(backupRecordRepository.findById(record.getId())).isEmpty();
        BackupSubscription subAfter = subscriptionRepository.findByTenantId(tenantId).orElseThrow();
        assertThat(subAfter.getStorageUsedBytes()).isEqualTo(0L);
    }
}
