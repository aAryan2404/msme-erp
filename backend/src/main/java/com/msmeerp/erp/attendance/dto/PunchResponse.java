package com.msmeerp.erp.attendance.dto;

import com.msmeerp.erp.domain.PunchMethod;
import com.msmeerp.erp.domain.PunchType;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public record PunchResponse(
        UUID punchId,
        UUID employeeId,
        PunchType punchType,
        PunchMethod punchMethod,
        OffsetDateTime capturedAt,
        LocalDate workDate) {
}
