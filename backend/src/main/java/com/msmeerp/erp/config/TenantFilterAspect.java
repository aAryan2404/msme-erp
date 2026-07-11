package com.msmeerp.erp.config;

import jakarta.persistence.EntityManager;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.hibernate.Session;
import org.springframework.stereotype.Component;

/**
 * Enables Hibernate's "tenantFilter" (declared on TenantAwareEntity) on the
 * current session before every Spring Data repository call.
 *
 * Why an aspect instead of enabling the filter once per request: the
 * EntityManager backing a Spring Data repository is only bound to a real
 * Hibernate Session once a transaction is active, and enabling a filter on
 * a session that gets closed/replaced between requests would silently stop
 * working. Re-enabling it (idempotently - same tenantId every time within
 * one request) right before each repository call, once a transaction is
 * definitely open, is the reliable place to do it.
 *
 * If TenantContext has no tenant set (e.g. a request that hasn't
 * authenticated yet, or a deliberately tenant-root operation like reading
 * the `tenant` table itself), the filter is simply left disabled for that
 * call - callers working with genuinely tenant-root data should not be
 * silently filtered to nothing.
 */
@Aspect
@Component
@RequiredArgsConstructor
public class TenantFilterAspect {

    private final EntityManager entityManager;

    @Before("execution(* org.springframework.data.jpa.repository.JpaRepository+.*(..))")
    public void enableTenantFilter() {
        UUID tenantId = TenantContext.getCurrentTenantId();
        if (tenantId == null) {
            return;
        }
        Session session = entityManager.unwrap(Session.class);
        session.enableFilter("tenantFilter").setParameter("tenantId", tenantId);
    }
}
