package com.msmeerp.erp.persistent.entity;

import com.msmeerp.erp.domain.EmploymentType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

/**
 * The single identity spine a person is resolved against everywhere in the
 * kernel: kiosk punches, biometric enrollment, RBAC, notifications. It
 * deliberately carries no employment-type-specific detail (designation,
 * PF number, daily rate, ...) - that lives in EmployeeProfilePermanent or
 * EmployeeProfileContract, which the attendance/kiosk kernel never has to
 * touch.
 */
@Getter
@Setter
@Entity
@Table(name = "employee")
public class Employee extends TenantAwareEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plant_id", nullable = false)
    private Plant plant;

    // Unique per tenant (across all plants), not per plant - locked in
    // explicitly so a worker's code survives a transfer between plants.
    @Column(name = "employee_code", nullable = false)
    private String employeeCode;

    @Column(name = "first_name", nullable = false)
    private String firstName;

    @Column(name = "last_name")
    private String lastName;

    private String phone;

    private String email;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(name = "photo_url")
    private String photoUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "employment_type", nullable = false)
    private EmploymentType employmentType;

    @Column(nullable = false)
    private String status = "ACTIVE";

    // Nullable - PIN-punch is an opt-in kiosk credential, separate from any
    // app_user login password. Hashed the same way as app_user.passwordHash
    // (see PinPunchService), never stored or logged in plaintext.
    @Column(name = "pin_hash")
    private String pinHash;
}
