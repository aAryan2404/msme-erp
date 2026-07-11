package com.msmeerp.erp.attendance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Called from the kiosk after its camera scans the worker's phone-displayed QR. */
public record QrPunchRedeemRequest(
        @NotBlank String token, @NotNull UUID deviceId, @NotNull OffsetDateTime capturedAt) {
}
