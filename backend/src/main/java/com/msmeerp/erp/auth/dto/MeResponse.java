package com.msmeerp.erp.auth.dto;

import java.util.List;
import java.util.UUID;

/**
 * Read straight off the verified JWT's claims (via SecurityContext), not
 * re-queried from the database - this is "what does the caller's current
 * token grant them right now", useful for a client to sanity-check a
 * stored token before using it.
 */
public record MeResponse(UUID userId, UUID tenantId, String username, List<String> authorities) {
}
