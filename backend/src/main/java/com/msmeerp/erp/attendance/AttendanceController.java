package com.msmeerp.erp.attendance;

import com.msmeerp.erp.attendance.dto.BiometricPunchRequest;
import com.msmeerp.erp.attendance.dto.ExceptionResolutionRequest;
import com.msmeerp.erp.attendance.dto.PinPunchRequest;
import com.msmeerp.erp.attendance.dto.PunchResponse;
import com.msmeerp.erp.attendance.dto.QrPunchRedeemRequest;
import com.msmeerp.erp.attendance.dto.QrTokenRequest;
import com.msmeerp.erp.attendance.dto.QrTokenResponse;
import com.msmeerp.erp.security.AuthenticatedPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Attendance", description = "Employee attendance tracking and punch management endpoints")
public class AttendanceController {

    private final AttendanceService attendanceService;

    @PostMapping("/api/attendance/punch/biometric")
    @Operation(
            summary = "Record biometric punch",
            description = "Record employee attendance punch using biometric data (fingerprint/face recognition)")
    @SecurityRequirement(name = "Bearer Authentication")
    @ApiResponses(value = {
        @ApiResponse(
                responseCode = "200",
                description = "Punch recorded successfully",
                content = @Content(schema = @Schema(implementation = PunchResponse.class))),
        @ApiResponse(responseCode = "400", description = "Invalid biometric data or request format"),
        @ApiResponse(responseCode = "401", description = "Missing or invalid JWT token"),
        @ApiResponse(responseCode = "404", description = "Device or employee not found")
    })
    public PunchResponse punchBiometric(@Valid @RequestBody BiometricPunchRequest request) {
        return attendanceService.recordBiometricPunch(request);
    }

    // Called from the worker's own phone (Employee Self-Service PWA), not a kiosk.
    @PostMapping("/api/attendance/qr-token")
    @Operation(
            summary = "Generate QR token for punch",
            description = "Generate a temporary QR code token on employee's phone for contactless check-in at kiosk")
    @SecurityRequirement(name = "Bearer Authentication")
    @ApiResponses(value = {
        @ApiResponse(
                responseCode = "200",
                description = "QR token generated successfully",
                content = @Content(schema = @Schema(implementation = QrTokenResponse.class))),
        @ApiResponse(responseCode = "400", description = "Invalid request format"),
        @ApiResponse(responseCode = "401", description = "Missing or invalid JWT token"),
        @ApiResponse(responseCode = "404", description = "Employee not found")
    })
    public QrTokenResponse generateQrToken(@Valid @RequestBody QrTokenRequest request) {
        return attendanceService.generateQrToken(request);
    }

    // Called from a kiosk after its camera scans the phone-displayed QR.
    @PostMapping("/api/attendance/punch/qr")
    @Operation(
            summary = "Redeem QR punch",
            description = "Kiosk scans employee's phone QR code to record punch without biometric or PIN")
    @SecurityRequirement(name = "Bearer Authentication")
    @ApiResponses(value = {
        @ApiResponse(
                responseCode = "200",
                description = "QR punch redeemed successfully",
                content = @Content(schema = @Schema(implementation = PunchResponse.class))),
        @ApiResponse(responseCode = "400", description = "Invalid or expired QR token"),
        @ApiResponse(responseCode = "401", description = "Missing or invalid JWT token"),
        @ApiResponse(responseCode = "404", description = "Device or employee not found")
    })
    public PunchResponse punchQr(@Valid @RequestBody QrPunchRedeemRequest request) {
        return attendanceService.redeemQrPunch(request);
    }

    @PostMapping("/api/attendance/punch/pin")
    @Operation(
            summary = "Record PIN punch",
            description = "Record employee attendance punch using PIN code")
    @SecurityRequirement(name = "Bearer Authentication")
    @ApiResponses(value = {
        @ApiResponse(
                responseCode = "200",
                description = "Punch recorded successfully",
                content = @Content(schema = @Schema(implementation = PunchResponse.class))),
        @ApiResponse(responseCode = "400", description = "Invalid PIN or request format"),
        @ApiResponse(responseCode = "401", description = "Missing or invalid JWT token"),
        @ApiResponse(responseCode = "404", description = "Device or employee not found")
    })
    public PunchResponse punchPin(@Valid @RequestBody PinPunchRequest request) {
        return attendanceService.recordPinPunch(request);
    }

    @PostMapping("/api/attendance/exceptions/{exceptionId}/resolve")
    @Operation(
            summary = "Resolve attendance exception",
            description = "HR manager resolves an attendance anomaly or exception (late arrival, missing punch, etc.)")
    @SecurityRequirement(name = "Bearer Authentication")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "204", description = "Exception resolved successfully"),
        @ApiResponse(responseCode = "400", description = "Invalid request format"),
        @ApiResponse(responseCode = "401", description = "Missing or invalid JWT token"),
        @ApiResponse(responseCode = "403", description = "Insufficient permissions"),
        @ApiResponse(responseCode = "404", description = "Exception not found")
    })
    public ResponseEntity<Void> resolveException(
            @PathVariable UUID exceptionId,
            @Valid @RequestBody ExceptionResolutionRequest request,
            Authentication authentication) {
        var principal = (AuthenticatedPrincipal) authentication.getPrincipal();
        attendanceService.resolveException(exceptionId, principal.userId(), request);
        return ResponseEntity.noContent().build();
    }
}
