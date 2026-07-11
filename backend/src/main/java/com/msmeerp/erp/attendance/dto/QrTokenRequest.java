package com.msmeerp.erp.attendance.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** Called from the worker's own phone (Employee Self-Service PWA), not a kiosk. */
public record QrTokenRequest(@NotNull UUID employeeId) {
}
