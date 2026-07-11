package com.msmeerp.erp.attendance;

import static org.assertj.core.api.Assertions.assertThat;

import com.msmeerp.erp.domain.AttendanceDayStatus;
import com.msmeerp.erp.domain.PunchType;
import com.msmeerp.erp.persistent.entity.AttendancePunch;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

class AttendanceDayRollupCalculatorTest {

    private final AttendanceDayRollupCalculator calculator = new AttendanceDayRollupCalculator();

    private static AttendancePunch punch(PunchType type, int hour, int minute) {
        AttendancePunch punch = new AttendancePunch();
        punch.setPunchType(type);
        punch.setCapturedAt(OffsetDateTime.of(2026, 1, 15, hour, minute, 0, 0, ZoneOffset.UTC));
        return punch;
    }

    @Test
    void compute_withNoPunches_isAbsentWithZeroHours() {
        var rollup = calculator.compute(List.of());

        assertThat(rollup.firstIn()).isNull();
        assertThat(rollup.lastOut()).isNull();
        assertThat(rollup.totalHours()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(rollup.status()).isEqualTo(AttendanceDayStatus.ABSENT);
    }

    @Test
    void compute_singleCompletedPair_sumsExactlyThatInterval() {
        var rollup =
                calculator.compute(List.of(punch(PunchType.IN, 9, 0), punch(PunchType.OUT, 17, 0)));

        assertThat(rollup.firstIn()).isEqualTo(OffsetDateTime.of(2026, 1, 15, 9, 0, 0, 0, ZoneOffset.UTC));
        assertThat(rollup.lastOut()).isEqualTo(OffsetDateTime.of(2026, 1, 15, 17, 0, 0, 0, ZoneOffset.UTC));
        assertThat(rollup.totalHours()).isEqualByComparingTo(new BigDecimal("8.00"));
        assertThat(rollup.status()).isEqualTo(AttendanceDayStatus.PRESENT);
    }

    @Test
    void compute_lunchBreakInBetween_doesNotCountAsWorkTime() {
        // 09:00-13:00 morning, lunch 13:00-14:00 (excluded), 14:00-18:00
        // afternoon - total should be 8h, not the 9h first-in-to-last-out
        // span. This is the entire point of summing paired intervals
        // instead of just first-in/last-out.
        var rollup =
                calculator.compute(
                        List.of(
                                punch(PunchType.IN, 9, 0),
                                punch(PunchType.OUT, 13, 0),
                                punch(PunchType.IN, 14, 0),
                                punch(PunchType.OUT, 18, 0)));

        assertThat(rollup.firstIn()).isEqualTo(OffsetDateTime.of(2026, 1, 15, 9, 0, 0, 0, ZoneOffset.UTC));
        assertThat(rollup.lastOut()).isEqualTo(OffsetDateTime.of(2026, 1, 15, 18, 0, 0, 0, ZoneOffset.UTC));
        assertThat(rollup.totalHours()).isEqualByComparingTo(new BigDecimal("8.00"));
        assertThat(rollup.status()).isEqualTo(AttendanceDayStatus.PRESENT);
    }

    @Test
    void compute_trailingDanglingIn_doesNotContributeHoursButIsStillPresent() {
        // Completed morning pair, then a gate-pass OUT/IN, then a dangling
        // IN with no matching OUT yet (still on the floor, or a genuine
        // missing punch-out - either way the calculator can't know the end
        // time, so it must not fabricate one).
        var rollup =
                calculator.compute(
                        List.of(
                                punch(PunchType.IN, 9, 0),
                                punch(PunchType.OUT, 13, 0),
                                punch(PunchType.IN, 14, 0)));

        assertThat(rollup.firstIn()).isEqualTo(OffsetDateTime.of(2026, 1, 15, 9, 0, 0, 0, ZoneOffset.UTC));
        // lastOut reflects the last COMPLETED out, not the dangling in.
        assertThat(rollup.lastOut()).isEqualTo(OffsetDateTime.of(2026, 1, 15, 13, 0, 0, 0, ZoneOffset.UTC));
        assertThat(rollup.totalHours()).isEqualByComparingTo(new BigDecimal("4.00"));
        // Still PRESENT - a shift in progress is not ABSENT just because
        // its hours aren't finalized yet.
        assertThat(rollup.status()).isEqualTo(AttendanceDayStatus.PRESENT);
    }
}
