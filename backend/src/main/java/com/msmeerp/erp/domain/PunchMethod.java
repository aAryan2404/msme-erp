package com.msmeerp.erp.domain;

/**
 * The three-tier fraud-resistant punch design: BIOMETRIC (kiosk-mounted
 * fingerprint reader, matching happens on-device against locally cached
 * templates - by the time a punch reaches the backend the employee is
 * already identified) and QR (single-use, ~30-45s token generated on the
 * worker's own phone, redeemed by a kiosk camera scan) are for workers with
 * and without a smartphone respectively. PIN is the deliberately weakest
 * fallback tier - always paired with a mandatory kiosk photo and rate
 * limiting, see AttendanceService.
 */
public enum PunchMethod {
    BIOMETRIC,
    QR,
    PIN
}
