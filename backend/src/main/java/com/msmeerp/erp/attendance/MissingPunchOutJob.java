package com.msmeerp.erp.attendance;

import com.msmeerp.erp.config.TenantContext;
import com.msmeerp.erp.domain.AttendanceExceptionStatus;
import com.msmeerp.erp.domain.AttendanceExceptionType;
import com.msmeerp.erp.persistent.entity.AttendanceException;
import com.msmeerp.erp.persistent.entity.AttendancePunch;
import com.msmeerp.erp.persistent.repository.AttendanceExceptionRepository;
import com.msmeerp.erp.persistent.repository.AttendancePunchRepository;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Confirmed policy: an employee's dangling (unmatched) punch-IN, once old
 * enough that it can no longer plausibly be an in-progress shift, becomes
 * an OPEN AttendanceException - which AttendanceService then uses to block
 * that employee's next punch-IN until a supervisor resolves it.
 *
 * DANGLING_IN_THRESHOLD is a fixed, generous age cutoff rather than a real
 * per-shift (shift end + grace_minutes) calculation - ShiftAssignment
 * resolution isn't wired into the punch flow yet (see
 * AttendanceService#resolveWorkDate's javadoc for the same gap). This is a
 * deliberate, flagged simplification for this pass, not an oversight.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MissingPunchOutJob {

    private static final Duration DANGLING_IN_THRESHOLD = Duration.ofHours(14);

    private final AttendancePunchRepository attendancePunchRepository;
    private final AttendanceExceptionRepository attendanceExceptionRepository;

    // A fixed-interval scan rather than trying to time itself to each
    // employee's own shift end - see the threshold comment above. Idempotent
    // (existsByEmployeeIdAndWorkDateAndStatus guards duplicate OPEN rows
    // across runs), so a 30-minute cadence is simple and good enough here.
    @Scheduled(fixedDelay = 30, timeUnit = TimeUnit.MINUTES)
    @Transactional
    public void flagMissingPunchOuts() {
        // Cleared, not set to one tenant - this job legitimately scans
        // across every tenant, the same documented tenant-root fallback
        // TenantFilterAspect already supports for exactly this reason.
        TenantContext.clear();

        OffsetDateTime threshold = OffsetDateTime.now().minus(DANGLING_IN_THRESHOLD);
        List<AttendancePunch> dangling = attendancePunchRepository.findDanglingInPunchesOlderThan(threshold);

        int created = 0;
        for (AttendancePunch punch : dangling) {
            // .toLocalDate() alone is not safe here: an OffsetDateTime's
            // offset is whatever it happens to carry, and Postgres'
            // timestamptz normalizes the offset on read-back (observed:
            // UTC) regardless of what offset was used on insert - the same
            // instant can report a different calendar date depending on
            // whether this AttendancePunch is a fresh in-memory object or
            // one just loaded from the DB. Converting through Instant/UTC
            // explicitly makes this deterministic. This is still the
            // simple, not-yet-shift-timezone-aware placeholder noted
            // elsewhere (proper plant/shift-local date anchoring is a
            // follow-up once ShiftAssignment is wired into the punch flow)
            // - it's fixed to be consistent, not yet fixed to be
            // plant-timezone-correct.
            LocalDate workDate = punch.getCapturedAt().toInstant().atOffset(java.time.ZoneOffset.UTC).toLocalDate();
            UUID employeeId = punch.getEmployee().getId();
            if (attendanceExceptionRepository.existsByEmployeeIdAndWorkDateAndStatus(
                    employeeId, workDate, AttendanceExceptionStatus.OPEN)) {
                continue; // already flagged by an earlier run
            }

            AttendanceException exception = new AttendanceException();
            exception.setTenantId(punch.getTenantId());
            exception.setPlant(punch.getPlant());
            exception.setEmployee(punch.getEmployee());
            exception.setWorkDate(workDate);
            exception.setType(AttendanceExceptionType.MISSING_PUNCH_OUT);
            exception.setStatus(AttendanceExceptionStatus.OPEN);
            attendanceExceptionRepository.save(exception);
            created++;

            // Extension point for the (not yet built) NotificationService:
            // per the confirmed design, this is where the shift's Line
            // Supervisor gets notified, escalating to the Plant Manager if
            // unresolved after a configurable window. Logging only for now
            // so that intent isn't silently dropped.
            log.info(
                    "Missing punch-out exception created employeeId={} plantId={} workDate={} "
                            + "- notification dispatch not implemented yet",
                    employeeId, punch.getPlant().getId(), workDate);
        }
        if (created > 0) {
            log.info("MissingPunchOutJob created {} new attendance exception(s)", created);
        }
    }
}
