package com.msmeerp.erp.domain;

/**
 * The migration comment on attendance_exception lists BIOMETRIC_NO_MATCH
 * and RAPID_DUPLICATE_PUNCH as future exception types alongside this one -
 * only MISSING_PUNCH_OUT is actually produced by any code yet
 * (MissingPunchOutJob), so that's the only value declared here. Add the
 * others when the code that detects them actually exists, not before.
 */
public enum AttendanceExceptionType {
    MISSING_PUNCH_OUT
}
