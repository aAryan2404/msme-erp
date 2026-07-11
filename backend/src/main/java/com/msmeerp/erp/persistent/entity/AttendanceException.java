package com.msmeerp.erp.persistent.entity;

import com.msmeerp.erp.domain.AttendanceExceptionStatus;
import com.msmeerp.erp.domain.AttendanceExceptionType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;

/**
 * Confirmed policy (see MissingPunchOutJob / AttendanceService): an OPEN
 * row here BLOCKS that employee's next punch-IN until resolved. Recipient
 * resolution for the (not yet built) notification is RBAC user_role +
 * plant_id scope, not stored on this row - see the V2 migration comment.
 */
@Getter
@Setter
@Entity
@Table(name = "attendance_exception")
public class AttendanceException extends TenantAwareCreatedOnlyEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plant_id", nullable = false)
    private Plant plant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @Column(name = "work_date", nullable = false)
    private LocalDate workDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AttendanceExceptionType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AttendanceExceptionStatus status = AttendanceExceptionStatus.OPEN;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resolved_by")
    private AppUser resolvedBy;

    @Column(name = "resolved_at")
    private OffsetDateTime resolvedAt;

    @Column(name = "resolution_note")
    private String resolutionNote;
}
