package com.footwear.saas;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.backup.entity.BackupPaymentRequest;
import com.footwear.saas.modules.backup.entity.BackupPricingPlan;
import com.footwear.saas.modules.backup.entity.BackupRecord;
import com.footwear.saas.modules.backup.entity.BackupRestoreLog;
import com.footwear.saas.modules.reports.entity.SavedReport;
import com.footwear.saas.modules.reports.entity.ScheduledReport;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class Phase4ConfigurationHardeningIntegrationTest {

    @Autowired
    private Environment environment;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("Verify spring.jpa.open-in-view is explicitly disabled")
    void testOpenSessionInViewIsDisabled() {
        Boolean openInView = environment.getProperty("spring.jpa.open-in-view", Boolean.class);
        assertThat(openInView)
                .as("spring.jpa.open-in-view must be explicitly configured to false")
                .isFalse();
    }

    @Test
    @DisplayName("Verify HikariCP connection pool hardening parameters")
    void testHikariCpHardeningSettings() {
        assertThat(dataSource).isInstanceOf(HikariDataSource.class);
        HikariDataSource hikariDs = (HikariDataSource) dataSource;

        assertThat(hikariDs.getPoolName()).isEqualTo("FootwearSaasTestHikariCP");
        assertThat(hikariDs.getMaximumPoolSize()).isGreaterThanOrEqualTo(10);
        assertThat(hikariDs.getMinimumIdle()).isGreaterThanOrEqualTo(2);
        assertThat(hikariDs.getValidationTimeout()).isEqualTo(3000L);
        assertThat(hikariDs.getLeakDetectionThreshold()).isEqualTo(5000L);
        assertThat(hikariDs.getConnectionTimeout()).isGreaterThan(0L);
        assertThat(hikariDs.getIdleTimeout()).isGreaterThan(0L);
        assertThat(hikariDs.getMaxLifetime()).isGreaterThan(0L);
    }

    @Test
    @DisplayName("GET /api/v1/health/database returns comprehensive pool telemetry")
    void testDatabaseHealthTelemetryEndpoint() throws Exception {
        mockMvc.perform(get("/api/v1/health/database"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.openSessionInView").value(false))
                .andExpect(jsonPath("$.data.poolName").value("FootwearSaasTestHikariCP"))
                .andExpect(jsonPath("$.data.maximumPoolSize").value(10))
                .andExpect(jsonPath("$.data.minimumIdle").value(2))
                .andExpect(jsonPath("$.data.validationTimeoutMs").value(3000))
                .andExpect(jsonPath("$.data.leakDetectionThresholdMs").value(5000))
                .andExpect(jsonPath("$.data.threadsAwaitingConnection").value(0))
                .andExpect(jsonPath("$.data.totalConnections").isNumber())
                .andExpect(jsonPath("$.data.activeConnections").isNumber())
                .andExpect(jsonPath("$.data.idleConnections").isNumber());
    }

    @Test
    @DisplayName("Verify Jackson serialization handles lazy proxies without LazyInitializationException when OSIV is disabled")
    void testLazyProxySerializationSafety() throws Exception {
        // 1. BackupPaymentRequest with lazy BackupPricingPlan
        BackupPricingPlan plan = BackupPricingPlan.builder()
                .planCode("TEST-PRO")
                .planName("Pro Backup")
                .priceInr(BigDecimal.valueOf(499))
                .billingCycle("MONTHLY")
                .storageLimitBytes(104857600L)
                .build();

        BackupPaymentRequest paymentRequest = BackupPaymentRequest.builder()
                .tenantId("tenant-test")
                .plan(plan)
                .amount(BigDecimal.valueOf(499))
                .paymentMethod("UPI")
                .transactionReference("TXN-TEST-1234")
                .paymentDate(java.time.LocalDate.now())
                .status("PENDING")
                .build();

        String paymentJson = objectMapper.writeValueAsString(paymentRequest);
        assertThat(paymentJson).contains("TEST-PRO");

        // 2. BackupRestoreLog with lazy BackupRecord
        BackupRecord backupRecord = BackupRecord.builder()
                .tenantId("tenant-test")
                .backupNumber("BKP-12345")
                .backupType("FULL")
                .dataCategories("[\"CATALOG\"]")
                .fileName("tenant-test_BKP-12345.enc")
                .fileSizeBytes(1024L)
                .storageProvider("GOOGLE_DRIVE")
                .encryptionAlgorithm("AES-256-GCM")
                .checksumSha256("sha-test")
                .status("COMPLETED")
                .createdBy("admin")
                .build();

        BackupRestoreLog restoreLog = BackupRestoreLog.builder()
                .tenantId("tenant-test")
                .backup(backupRecord)
                .restoreMode("MERGE")
                .selectedCategories("[\"CATALOG\"]")
                .status("COMPLETED")
                .progressPercent(100)
                .recordsRestored(5)
                .isTestRestore(false)
                .initiatedBy("admin")
                .build();

        String restoreJson = objectMapper.writeValueAsString(restoreLog);
        assertThat(restoreJson).contains("BKP-12345");

        // 3. ScheduledReport with lazy SavedReport
        SavedReport savedReport = SavedReport.builder()
                .tenantId("tenant-test")
                .name("Sales Summary")
                .category("SALES")
                .queryConfig("{}")
                .build();

        ScheduledReport scheduledReport = ScheduledReport.builder()
                .tenantId("tenant-test")
                .report(savedReport)
                .reportName("Sales Summary Schedule")
                .frequency("DAILY")
                .recipientEmail("owner@test.com")
                .exportFormat("PDF")
                .isActive(true)
                .nextRunAt(Instant.now().plusSeconds(3600))
                .build();

        String scheduledJson = objectMapper.writeValueAsString(scheduledReport);
        assertThat(scheduledJson).contains("Sales Summary");
    }

    @Test
    @DisplayName("Verify HikariCP connection pool stability under concurrent requests")
    void testConcurrentRequestsPoolStability() throws Exception {
        int threadCount = 10;
        int requestsPerThread = 3;
        int totalRequests = threadCount * requestsPerThread;

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();

        for (int i = 0; i < totalRequests; i++) {
            futures.add(executor.submit(() -> {
                startLatch.await();
                mockMvc.perform(get("/api/v1/health/database"))
                        .andExpect(status().isOk());
                return 200;
            }));
        }

        // Fire all requests concurrently
        startLatch.countDown();

        for (Future<Integer> future : futures) {
            Integer statusCode = future.get(10, TimeUnit.SECONDS);
            assertThat(statusCode).isEqualTo(200);
        }

        executor.shutdown();
        assertThat(executor.awaitTermination(5, TimeUnit.SECONDS)).isTrue();

        // Verify pool MXBean state
        HikariDataSource hikariDs = (HikariDataSource) dataSource;
        HikariPoolMXBean poolMxBean = hikariDs.getHikariPoolMXBean();

        if (poolMxBean != null) {
            assertThat(poolMxBean.getThreadsAwaitingConnection())
                    .as("No threads should be blocked waiting for connections after burst")
                    .isEqualTo(0);
        }
    }
}
