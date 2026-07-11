package com.msmeerp.erp.persistent.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Filter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * 1:1 profile extension of Employee, present only when employmentType =
 * PERMANENT. Shares its primary key with the owning Employee row (via
 * @MapsId) rather than having its own generated id or extending
 * TenantAwareEntity/BaseEntity - which is why it declares tenant_id and
 * the tenantFilter reference directly instead of inheriting them; the
 * filter definition itself is already registered once, on
 * TenantAwareEntity, and is reused here by name.
 *
 * Payroll and HR-admin screens read this table; the attendance/kiosk
 * kernel never does.
 */
@Getter
@Setter
@Entity
@Table(name = "employee_profile_permanent")
@EntityListeners(AuditingEntityListener.class)
@Filter(name = "tenantFilter", condition = "tenant_id = :tenantId")
public class EmployeeProfilePermanent {

    @Id
    @Column(name = "employee_id")
    private UUID employeeId;

    @OneToOne(fetch = FetchType.LAZY)
    @MapsId
    @JoinColumn(name = "employee_id")
    private Employee employee;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "designation_id")
    private Designation designation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;

    @Column(name = "date_of_joining")
    private LocalDate dateOfJoining;

    @Column(name = "pf_number")
    private String pfNumber;

    @Column(name = "esi_number")
    private String esiNumber;

    @Column(name = "bank_account_no")
    private String bankAccountNo;

    @Column(name = "bank_ifsc")
    private String bankIfsc;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;
}
