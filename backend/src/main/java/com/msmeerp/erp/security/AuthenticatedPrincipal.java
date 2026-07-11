package com.msmeerp.erp.security;

import java.util.UUID;

/**
 * The Authentication#getPrincipal() populated by JwtAuthenticationFilter
 * from a verified access token's claims - what a controller/service reads
 * to know "who is making this request and for which tenant", without
 * re-querying AppUser on every request.
 */
public record AuthenticatedPrincipal(UUID userId, UUID tenantId, String username) {
}
