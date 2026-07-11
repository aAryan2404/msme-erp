package com.msmeerp.erp.config;

import jakarta.persistence.EntityManager;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.hibernate.Session;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Enables Hibernate's "tenantFilter" (declared on TenantAwareEntity) on the
 * current session before every Spring Data repository call.
 *
 * Uses TransactionTemplate, not @Transactional on this method - see the
 * incident this comment describes.
 *
 * First attempt was a plain @Before advice, unwrapping the EntityManager's
 * Session and calling enableFilter. That silently did nothing:
 * SimpleJpaRepository's own methods are @Transactional(REQUIRED), Spring
 * gives that advisor Ordered.LOWEST_PRECEDENCE by default (innermost -
 * transaction opens as late as possible, right before the repository
 * method body), a plain @Before at the same join point defaults to the
 * same precedence, and in this codebase the tie resolved with this
 * aspect's advice running BEFORE that transaction opened. Spring's shared
 * EntityManager proxy responds to a call with no transaction bound by
 * silently creating a throwaway, non-transactional Session rather than
 * throwing - enableFilter took effect on THAT session, and the real query
 * moments later ran on a completely different, unfiltered one. Nothing
 * failed loudly - it just silently returned every tenant's rows, which is
 * exactly the bug TenantIsolationIntegrationTest exists to catch, and did.
 *
 * Second attempt added @Transactional(REQUIRED) directly on this advice
 * method, reasoning that opening the transaction here would make the
 * nested repository call join it instead of racing it. Also had zero
 * effect (confirmed via TransactionSynchronizationManager.
 * isActualTransactionActive() logging right inside this method: false).
 * The reason: @Transactional only works on a method invoked THROUGH the
 * declaring bean's own Spring proxy. An @Aspect's advice method is invoked
 * directly by the AOP framework's interceptor machinery when the pointcut
 * matches on a DIFFERENT bean (the repository) - that invocation never
 * passes through TenantFilterAspect's own proxy, so its own
 * annotation-driven transaction management can't engage. This is a
 * structural limitation, not a bug to route around with @Order tuning.
 *
 * TransactionTemplate.execute(...) sidesteps both problems: it opens (or
 * joins) a transaction programmatically via PlatformTransactionManager
 * directly, with no dependency on proxying at all. The filter gets enabled
 * on the session that transaction is bound to, then proceed() is called
 * from inside that same callback, so the nested repository call
 * (PROPAGATION_REQUIRED, Spring's default) joins this already-open
 * transaction and runs on the exact session the filter was just enabled
 * on - by construction, not by hoping the AOP ordering cooperates.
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
    private final PlatformTransactionManager transactionManager;

    @Around("execution(* org.springframework.data.jpa.repository.JpaRepository+.*(..))")
    public Object enableTenantFilterThenProceed(ProceedingJoinPoint joinPoint) throws Throwable {
        UUID tenantId = TenantContext.getCurrentTenantId();
        if (tenantId == null) {
            return joinPoint.proceed();
        }

        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        return transactionTemplate.execute(status -> {
            Session session = entityManager.unwrap(Session.class);
            session.enableFilter("tenantFilter").setParameter("tenantId", tenantId);
            try {
                return joinPoint.proceed();
            } catch (RuntimeException e) {
                throw e;
            } catch (Throwable e) {
                throw new IllegalStateException("Checked exception from repository call under tenant filter", e);
            }
        });
    }
}
