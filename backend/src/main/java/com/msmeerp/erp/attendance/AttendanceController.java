package com.msmeerp.erp.attendance;

import com.msmeerp.erp.attendance.dto.BiometricPunchRequest;
import com.msmeerp.erp.attendance.dto.ExceptionResolutionRequest;
import com.msmeerp.erp.attendance.dto.PinPunchRequest;
import com.msmeerp.erp.attendance.dto.PunchResponse;
import com.msmeerp.erp.attendance.dto.QrPunchRedeemRequest;
import com.msmeerp.erp.attendance.dto.QrTokenRequest;
import com.msmeerp.erp.attendance.dto.QrTokenResponse;
import com.msmeerp.erp.security.AuthenticatedPrincipal;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * No SecurityConfig change needed - every path here falls under the
 * existing "anyRequest().authenticated()" default (only /api/auth/login and
 * the doc endpoints are permitAll). Note this means a caller needs a valid
 * app_user JWT to reach these endpoints; there is no separate kiosk-device
 * credential yet (that's future device-provisioning scope, not this pass) -
 * deviceId/employeeId in the request bodies are validated against the
 * database (tenant, active status) but not against a device-specific token.
 */
@RestController
@RequiredArgsConstructor
public class AttendanceController {

    private final AttendanceService attendanceService;

    @PostMapping("/api/attendance/punch/biometric")
    public PunchResponse punchBiometric(@Valid @RequestBody BiometricPunchRequest request) {
        return attendanceService.recordBiometricPunch(request);
    }

    // Called from the worker's own phone (Employee Self-Service PWA), not a kiosk.
    @PostMapping("/api/attendance/qr-token")
    public QrTokenResponse generateQrToken(@Valid @RequestBody QrTokenRequest request) {
        return attendanceService.generateQrToken(request);
    }

    // Called from a kiosk after its camera scans the phone-displayed QR.
    @PostMapping("/api/attendance/punch/qr")
    public PunchResponse punchQr(@Valid @RequestBody QrPunchRedeemRequest request) {
        return attendanceService.redeemQrPunch(request);
    }

    @PostMapping("/api/attendance/punch/pin")
    public PunchResponse punchPin(@Valid @RequestBody PinPunchRequest request) {
        return attendanceService.recordPinPunch(request);
    }

    @PostMapping("/api/attendance/exceptions/{exceptionId}/resolve")
    public ResponseEntity<Void> resolveException(
            @PathVariable UUID exceptionId,
            @Valid @RequestBody ExceptionResolutionRequest request,
            Authentication authentication) {
        var principal = (AuthenticatedPrincipal) authentication.getPrincipal();
        attendanceService.resolveException(exceptionId, principal.userId(), request);
        return ResponseEntity.noContent().build();
    }
}
