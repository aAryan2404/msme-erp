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
 * templateReference is a hash/reference to the enrolled fingerprint
 * template, NEVER a raw scan - see the V2 migration comment. Actual
 * fingerprint matching happens on the kiosk device against its locally
 * cached templates; the backend never receives or compares raw biometric
 * data, it only records that an enrollment exists (AttendanceService checks
 * for an ACTIVE row here before accepting a biometric punch assertion, as
 * an integrity check against a device bug reporting an unenrolled
 * employeeId - not as the match itself).
 */
@Getter
@Setter
@Entity
@Table(name = "biometric_enrollment")
public class BiometricEnrollment extends TenantAwareBareEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @Column(name = "template_reference", nullable = false)
    private String templateReference;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "enrolled_on_device_id")
    private Device enrolledOnDevice;

    @Column(name = "enrolled_at", nullable = false)
    private OffsetDateTime enrolledAt;

    @Column(nullable = false)
    private String status = "ACTIVE";
}
