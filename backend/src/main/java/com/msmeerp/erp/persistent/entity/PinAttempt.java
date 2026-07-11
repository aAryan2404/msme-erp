package com.msmeerp.erp.persistent.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;

/**
 * One row per PIN-punch attempt (success or failure) - AttendanceService
 * counts recent failures here to decide whether an employee's PIN-punch
 * ability is currently locked out. Also doubles as a security-relevant
 * audit trail, which a single mutable failure-counter column would not.
 */
@Getter
@Setter
@Entity
@Table(name = "pin_attempt")
public class PinAttempt extends TenantAwareBareEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "device_id", nullable = false)
    private Device device;

    @Column(nullable = false)
    private boolean succeeded;

    @Column(name = "attempted_at", nullable = false)
    private OffsetDateTime attemptedAt;
}
