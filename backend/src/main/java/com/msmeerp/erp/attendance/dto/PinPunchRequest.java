package com.msmeerp.erp.attendance.dto;

import com.msmeerp.erp.domain.PunchReason;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * photoUrl is required, not optional - the confirmed design pairs every PIN
 * punch with a kiosk-camera photo, since PIN is the weakest of the three
 * punch tiers and the photo is the actual fraud deterrent for it. reason is
 * optional and only meaningful when this punch resolves to OUT (ignored for
 * IN) - the PIN flow already puts the worker through an identity-selection
 * screen, so it's the natural place to also offer a LUNCH/GATE_PASS/etc tag,
 * unlike the one-tap BIOMETRIC/QR flows.
 */
public record PinPunchRequest(
        @NotNull UUID employeeId,
        @NotNull UUID deviceId,
        @NotBlank String pin,
        @NotNull OffsetDateTime capturedAt,
        @NotBlank String photoUrl,
        PunchReason reason) {
}
