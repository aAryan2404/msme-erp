package com.msmeerp.erp.attendance.dto;

import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;

public record ExceptionResolutionRequest(@NotNull OffsetDateTime actualOutTime, String resolutionNote) {
}
