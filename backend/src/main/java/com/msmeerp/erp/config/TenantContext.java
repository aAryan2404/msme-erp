package com.msmeerp.erp.config;

import java.util.UUID;

/**
 * Holds "which tenant is this request for" for the lifetime of one thread
 * handling one request. Set by JwtAuthenticationFilter (from a verified
 * JWT claim) at the start of a request, read by TenantFilterAspect before
 * every repository call, and always cleared at the end of the request - a
 * ThreadLocal that outlives its request is a leak into whatever unrelated
 * request reuses that thread next, which for tenant isolation would be a
 * serious bug, not just a memory leak.
 */
public final class TenantContext {

    private static final ThreadLocal<UUID> CURRENT_TENANT_ID = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void setCurrentTenantId(UUID tenantId) {
        CURRENT_TENANT_ID.set(tenantId);
    }

    public static UUID getCurrentTenantId() {
        return CURRENT_TENANT_ID.get();
    }

    public static void clear() {
        CURRENT_TENANT_ID.remove();
    }
}
