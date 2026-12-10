package com.footwear.saas.modules.reports.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

@Component
public class ScheduledReportLockManager {

    private static final Logger log = LoggerFactory.getLogger(ScheduledReportLockManager.class);
    private static final long LOCK_NAMESPACE = 88_000_000_000_000_000L;

    private final DataSource dataSource;
    private final ConcurrentHashMap<Long, ReentrantLock> localFallbackLocks = new ConcurrentHashMap<>();

    public ScheduledReportLockManager(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public static class LockHandle implements AutoCloseable {
        private final Connection connection;
        private final Long scheduleId;
        private final boolean acquired;
        private final boolean isPostgres;
        private final ReentrantLock localLock;

        public LockHandle(Connection connection, Long scheduleId, boolean acquired, boolean isPostgres, ReentrantLock localLock) {
            this.connection = connection;
            this.scheduleId = scheduleId;
            this.acquired = acquired;
            this.isPostgres = isPostgres;
            this.localLock = localLock;
        }

        public boolean isAcquired() {
            return acquired;
        }

        @Override
        public void close() {
            try {
                if (acquired) {
                    if (isPostgres && connection != null && !connection.isClosed()) {
                        try (PreparedStatement ps = connection.prepareStatement("SELECT pg_advisory_unlock(?)")) {
                            ps.setLong(1, LOCK_NAMESPACE + scheduleId);
                            ps.execute();
                            log.debug("Released PostgreSQL advisory lock for schedule {}", scheduleId);
                        } catch (Exception e) {
                            log.warn("Failed to release PostgreSQL advisory lock for schedule {}: {}", scheduleId, e.getMessage());
                        }
                    } else if (localLock != null && localLock.isHeldByCurrentThread()) {
                        localLock.unlock();
                        log.debug("Released local fallback lock for schedule {}", scheduleId);
                    }
                }
            } catch (Exception e) {
                log.warn("Error during lock close for schedule {}: {}", scheduleId, e.getMessage());
            } finally {
                if (connection != null) {
                    try {
                        connection.close();
                    } catch (Exception ignored) {}
                }
            }
        }
    }

    public LockHandle tryAcquireLock(Long scheduleId) {
        if (scheduleId == null) {
            return new LockHandle(null, null, false, false, null);
        }

        Connection conn = null;
        try {
            conn = dataSource.getConnection();
            DatabaseMetaData metaData = conn.getMetaData();
            String dbProductName = metaData.getDatabaseProductName();
            boolean isPostgres = dbProductName != null && dbProductName.toLowerCase().contains("postgres");

            if (isPostgres) {
                long lockKey = LOCK_NAMESPACE + scheduleId;
                try (PreparedStatement ps = conn.prepareStatement("SELECT pg_try_advisory_lock(?)")) {
                    ps.setLong(1, lockKey);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next() && rs.getBoolean(1)) {
                            log.debug("Acquired PostgreSQL advisory lock for schedule {}", scheduleId);
                            return new LockHandle(conn, scheduleId, true, true, null);
                        }
                    }
                }
                // Not acquired
                conn.close();
                return new LockHandle(null, scheduleId, false, true, null);
            } else {
                // Non-Postgres fallback (e.g. H2 test profile)
                conn.close();
                ReentrantLock lock = localFallbackLocks.computeIfAbsent(scheduleId, k -> new ReentrantLock());
                boolean acquired = lock.tryLock();
                return new LockHandle(null, scheduleId, acquired, false, lock);
            }
        } catch (SQLException e) {
            log.error("SQLException while attempting to acquire lock for schedule {}: {}", scheduleId, e.getMessage());
            if (conn != null) {
                try { conn.close(); } catch (Exception ignored) {}
            }
            return new LockHandle(null, scheduleId, false, false, null);
        }
    }
}
