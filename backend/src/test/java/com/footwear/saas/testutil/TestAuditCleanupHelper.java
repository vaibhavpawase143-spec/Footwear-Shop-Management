package com.footwear.saas.testutil;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Isolated, test-only helper to clean up license audit logs during test suite teardown.
 * Prevents exposing deletion methods in the production LicenseAuditLogRepository.
 */
@Component
public class TestAuditCleanupHelper {

    private final JdbcTemplate jdbcTemplate;

    public TestAuditCleanupHelper(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public void deleteAuditLogsByTenantId(String tenantId) {
        jdbcTemplate.update("DELETE FROM license_audit_logs WHERE tenant_id = ?", tenantId);
    }

    @Transactional
    public void deleteAllLicenseAuditLogs() {
        jdbcTemplate.update("DELETE FROM license_audit_logs");
    }
}
