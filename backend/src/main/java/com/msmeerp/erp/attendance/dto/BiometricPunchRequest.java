package com.msmeerp.erp.attendance.dto;

import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * employeeId arrives already resolved - the fingerprint match happens on
 * the kiosk device against its locally cached templates, never on the
 * backend (see BiometricEnrollment's javadoc). matchScore is optional
 * telemetry from that on-device match, not something this API verifies.
 */
public record BiometricPunchRequest(
        @NotNull UUID employeeId,
        @NotNull UUID deviceId,
        @NotNull OffsetDateTime capturedAt,
        java.math.BigDecimal matchScore) {
}
