package com.footwear.saas.multitenancy;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class TenantContextTest {

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("Should set and retrieve tenant ID on current thread")
    void testSetAndGetTenantId() {
        TenantContext.setTenantId("tenant-123");
        assertThat(TenantContext.getTenantId()).isEqualTo("tenant-123");
    }

    @Test
    @DisplayName("Should clear tenant context")
    void testClearTenantId() {
        TenantContext.setTenantId("tenant-123");
        TenantContext.clear();
        assertThat(TenantContext.getTenantId()).isNull();
    }

    @Test
    @DisplayName("Should isolate tenant context across distinct threads")
    void testThreadIsolation() throws InterruptedException {
        TenantContext.setTenantId("main-tenant");

        AtomicReference<String> workerTenant = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);

        Thread worker = new Thread(() -> {
            workerTenant.set(TenantContext.getTenantId());
            TenantContext.setTenantId("worker-tenant");
            latch.countDown();
        });

        worker.start();
        latch.await();

        // Worker should not see main thread's tenant initially
        assertThat(workerTenant.get()).isNull();
        // Main thread should still retain its original tenant
        assertThat(TenantContext.getTenantId()).isEqualTo("main-tenant");
    }
}

