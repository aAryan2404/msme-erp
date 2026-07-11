package com.msmeerp.erp.persistent.repository;

import com.msmeerp.erp.persistent.entity.AttendancePunch;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AttendancePunchRepository extends JpaRepository<AttendancePunch, UUID> {

    // Used both to decide the next punch's IN/OUT type (last punch in the
    // window) and to feed AttendanceDayRollupCalculator (all punches in the
    // window, in order). The window is a [start, end) pair the caller
    // computes from the resolved work_date - see AttendanceService.
    List<AttendancePunch> findByEmployeeIdAndCapturedAtBetweenOrderByCapturedAtAsc(
            UUID employeeId, OffsetDateTime windowStart, OffsetDateTime windowEnd);

    // The real missing-punch-out signal: for each employee, their own MOST
    // RECENT punch (not "does today's rollup have a null last_out", which
    // misses the common case of a dangling IN after one or more already-
    // completed pairs earlier that day) is an IN older than the threshold.
    // See MissingPunchOutJob for why this is deliberately a fixed-age
    // heuristic rather than a real per-shift grace-period calculation.
    @Query(
            """
            select p from AttendancePunch p
            where p.punchType = com.msmeerp.erp.domain.PunchType.IN
              and p.capturedAt < :threshold
              and p.capturedAt = (
                  select max(p2.capturedAt) from AttendancePunch p2 where p2.employee = p.employee
              )
            """)
    List<AttendancePunch> findDanglingInPunchesOlderThan(@Param("threshold") OffsetDateTime threshold);
}
