package com.msmeerp.erp.persistent.entity;

import com.msmeerp.erp.domain.AttendanceDayStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;

/**
 * Derived/aggregated rollup - what Payroll and future Production
 * labor-costing consume, never raw punches. Recomputed synchronously by
 * AttendanceDayRollupCalculator right after every punch for that
 * employee+date (not a nightly batch - correctness matters more than
 * batching at this data volume). totalHours sums ALL paired IN/OUT
 * intervals in the day, not just first-in/last-out.
 */
@Getter
@Setter
@Entity
@Table(name = "attendance_day")
public class AttendanceDay extends TenantAwareEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plant_id", nullable = false)
    private Plant plant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @Column(name = "work_date", nullable = false)
    private LocalDate workDate;

    @Column(name = "first_in")
    private OffsetDateTime firstIn;

    @Column(name = "last_out")
    private OffsetDateTime lastOut;

    @Column(name = "total_hours")
    private BigDecimal totalHours;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AttendanceDayStatus status = AttendanceDayStatus.ABSENT;
}
