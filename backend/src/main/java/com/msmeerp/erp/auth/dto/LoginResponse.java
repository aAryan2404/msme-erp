package com.msmeerp.erp.auth.dto;

import java.util.List;
import java.util.UUID;

public record LoginResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        UUID tenantId,
        UUID userId,
        String username,
        List<String> authorities) {
}
