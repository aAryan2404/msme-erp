package com.msmeerp.erp.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * TenantContext is the entire cross-tenant isolation guarantee, so its
 * ThreadLocal behaviour - especially that it does NOT leak across threads
 * (the exact bug that would defeat tenant isolation on a pooled Tomcat
 * thread) - is worth pinning down explicitly, not just trusting the
 * javadoc's claim.
 */
class TenantContextTest {

    @AfterEach
    void clearAfterEachTest() {
        TenantContext.clear();
    }

    @Test
    void getCurrentTenantId_returnsNull_whenNothingSet() {
        assertThat(TenantContext.getCurrentTenantId()).isNull();
    }

    @Test
    void setAndGet_roundTripsTheSameValue() {
        UUID tenantId = UUID.randomUUID();
        TenantContext.setCurrentTenantId(tenantId);
        assertThat(TenantContext.getCurrentTenantId()).isEqualTo(tenantId);
    }

    @Test
    void clear_removesTheValue() {
        TenantContext.setCurrentTenantId(UUID.randomUUID());
        TenantContext.clear();
        assertThat(TenantContext.getCurrentTenantId()).isNull();
    }

    @Test
    void isNotVisibleToOtherThreads() throws InterruptedException {
        TenantContext.setCurrentTenantId(UUID.randomUUID());

        AtomicReference<UUID> seenOnOtherThread = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);
        Thread other =
                new Thread(
                        () -> {
                            seenOnOtherThread.set(TenantContext.getCurrentTenantId());
                            done.countDown();
                        });
        other.start();
        assertThat(done.await(5, TimeUnit.SECONDS)).isTrue();

        assertThat(seenOnOtherThread.get())
                .as("a fresh thread must never inherit another thread's tenant id")
                .isNull();
    }

    @Test
    void doesNotLeakBetweenSimulatedRequestsOnTheSameThread() {
        // Mirrors what a pooled Tomcat worker thread does across two
        // different requests for two different tenants - the exact
        // scenario JwtAuthenticationFilter's try/finally clear() guards
        // against.
        UUID tenantOne = UUID.randomUUID();
        TenantContext.setCurrentTenantId(tenantOne);
        assertThat(TenantContext.getCurrentTenantId()).isEqualTo(tenantOne);
        TenantContext.clear();

        assertThat(TenantContext.getCurrentTenantId())
                .as("clearing after request 1 must leave nothing for request 2 to accidentally read")
                .isNull();

        UUID tenantTwo = UUID.randomUUID();
        TenantContext.setCurrentTenantId(tenantTwo);
        assertThat(TenantContext.getCurrentTenantId()).isEqualTo(tenantTwo);
    }
}
