package com.msmeerp.erp.persistent.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

/**
 * Which shift an employee is on, from which date. Not yet consulted by
 * AttendanceService/rollup logic (work_date is resolved from the punch's
 * own captured_at for now, not from a shift lookup) - see the comment on
 * AttendanceDayRollupCalculator for why that's a known, deliberate gap
 * rather than an oversight.
 */
@Getter
@Setter
@Entity
@Table(name = "shift_assignment")
public class ShiftAssignment extends TenantAwareCreatedOnlyEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shift_id", nullable = false)
    private Shift shift;

    @jakarta.persistence.Column(name = "effective_date", nullable = false)
    private LocalDate effectiveDate;
}
