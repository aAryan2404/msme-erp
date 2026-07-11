package com.msmeerp.erp.attendance;

import com.msmeerp.erp.domain.AttendanceDayStatus;
import com.msmeerp.erp.domain.PunchType;
import com.msmeerp.erp.persistent.entity.AttendancePunch;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Pure computation, deliberately kept free of any repository/persistence
 * dependency so it's cheap to unit test exhaustively - AttendanceService
 * owns loading the punches and saving the result.
 *
 * Sums ALL completed IN/OUT pairs in the day (not just first-in/last-out),
 * so a lunch break or a mid-shift gate-pass trip doesn't silently count as
 * work time - that was the whole point of allowing multiple punch pairs
 * per day in the first place.
 *
 * A trailing, unmatched IN (worker still on the floor, or a genuine missing
 * punch-out) does not contribute to totalHours - there is no end instant to
 * measure to yet. firstIn/status still reflect it though: a shift in
 * progress is PRESENT, not ABSENT, even before its hours are finalized.
 */
@Component
public class AttendanceDayRollupCalculator {

    public record Rollup(
            OffsetDateTime firstIn, OffsetDateTime lastOut, BigDecimal totalHours, AttendanceDayStatus status) {
    }

    public Rollup compute(List<AttendancePunch> punchesForDayOrderedByCapturedAt) {
        if (punchesForDayOrderedByCapturedAt.isEmpty()) {
            return new Rollup(null, null, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), AttendanceDayStatus.ABSENT);
        }

        OffsetDateTime firstIn = null;
        OffsetDateTime lastOut = null;
        OffsetDateTime pendingIn = null;
        Duration total = Duration.ZERO;

        for (AttendancePunch punch : punchesForDayOrderedByCapturedAt) {
            if (punch.getPunchType() == PunchType.IN) {
                if (firstIn == null) {
                    firstIn = punch.getCapturedAt();
                }
                // A second IN before a matching OUT shouldn't happen under
                // AttendanceService's own toggle logic, but if it does
                // (e.g. a replayed/out-of-order sync), treat the newer IN
                // as the one to pair - losing an orphaned earlier IN's
                // interval is safer than double-counting it.
                pendingIn = punch.getCapturedAt();
            } else {
                if (pendingIn != null) {
                    total = total.plus(Duration.between(pendingIn, punch.getCapturedAt()));
                    pendingIn = null;
                }
                lastOut = punch.getCapturedAt();
            }
        }

        BigDecimal totalHours =
                BigDecimal.valueOf(total.toSeconds())
                        .divide(BigDecimal.valueOf(3600), 2, RoundingMode.HALF_UP);
        AttendanceDayStatus status = firstIn != null ? AttendanceDayStatus.PRESENT : AttendanceDayStatus.ABSENT;

        return new Rollup(firstIn, lastOut, totalHours, status);
    }
}
