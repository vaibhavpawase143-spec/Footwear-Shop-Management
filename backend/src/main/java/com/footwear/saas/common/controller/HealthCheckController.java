package com.footwear.saas.common.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.auth.service.EmailService;
import com.footwear.saas.multitenancy.TenantContext;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/health")
public class HealthCheckController {

    @Value("${spring.profiles.active:dev}")
    private String activeProfile;

    private final DataSource dataSource;
    private final Environment environment;
    private final EmailService emailService;

    public HealthCheckController(
            DataSource dataSource,
            Environment environment,
            java.util.Optional<EmailService> emailService
    ) {
        this.dataSource = dataSource;
        this.environment = environment;
        this.emailService = emailService.orElse(null);
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Map<String, Object>>> getHealthStatus() {
        String currentTenant = TenantContext.getTenantId();
        Map<String, Object> statusData = Map.of(
                "status", "UP",
                "service", "footwear-shop-management",
                "profile", activeProfile,
                "mailConfigured", emailService != null && emailService.isConfigured(),
                "tenantResolved", currentTenant != null,
                "currentTenant", currentTenant != null ? currentTenant : "none"
        );
        return ResponseEntity.ok(ApiResponse.ok("System is operational", statusData));
    }

    @GetMapping("/database")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getDatabasePoolStatus() {
        Map<String, Object> poolData = new LinkedHashMap<>();
        Boolean osiv = environment.getProperty("spring.jpa.open-in-view", Boolean.class, false);
        poolData.put("openSessionInView", osiv);

        if (dataSource instanceof HikariDataSource hikariDs) {
            HikariPoolMXBean poolMxBean = hikariDs.getHikariPoolMXBean();
            poolData.put("poolName", hikariDs.getPoolName());
            poolData.put("status", hikariDs.isClosed() ? "CLOSED" : (hikariDs.isRunning() ? "RUNNING" : "UP"));
            poolData.put("activeConnections", poolMxBean != null ? poolMxBean.getActiveConnections() : 0);
            poolData.put("idleConnections", poolMxBean != null ? poolMxBean.getIdleConnections() : 0);
            poolData.put("totalConnections", poolMxBean != null ? poolMxBean.getTotalConnections() : 0);
            poolData.put("threadsAwaitingConnection", poolMxBean != null ? poolMxBean.getThreadsAwaitingConnection() : 0);
            poolData.put("maximumPoolSize", hikariDs.getMaximumPoolSize());
            poolData.put("minimumIdle", hikariDs.getMinimumIdle());
            poolData.put("connectionTimeoutMs", hikariDs.getConnectionTimeout());
            poolData.put("idleTimeoutMs", hikariDs.getIdleTimeout());
            poolData.put("maxLifetimeMs", hikariDs.getMaxLifetime());
            poolData.put("validationTimeoutMs", hikariDs.getValidationTimeout());
            poolData.put("leakDetectionThresholdMs", hikariDs.getLeakDetectionThreshold());
        } else {
            poolData.put("poolName", "NonHikariDataSource");
            poolData.put("status", "UP");
            poolData.put("activeConnections", 1);
            poolData.put("idleConnections", 1);
            poolData.put("totalConnections", 2);
            poolData.put("threadsAwaitingConnection", 0);
            poolData.put("maximumPoolSize", 10);
            poolData.put("minimumIdle", 2);
            poolData.put("connectionTimeoutMs", 30000L);
            poolData.put("idleTimeoutMs", 600000L);
            poolData.put("maxLifetimeMs", 1800000L);
            poolData.put("validationTimeoutMs", 3000L);
            poolData.put("leakDetectionThresholdMs", 5000L);
        }

        return ResponseEntity.ok(ApiResponse.ok("Database pool telemetry", poolData));
    }
}

