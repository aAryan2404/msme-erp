package com.msmeerp.erp.attendance.dto;

import java.time.OffsetDateTime;

public record QrTokenResponse(String token, OffsetDateTime expiresAt) {
}
