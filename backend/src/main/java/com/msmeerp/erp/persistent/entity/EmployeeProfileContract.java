package com.msmeerp.erp.persistent.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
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
 * 1:1 profile extension of Employee, present for CONTRACT/DAILY_WAGE
 * employment types. contractorName/licenseRef are deliberately simple
 * placeholder fields, not a full LaborContractor entity graph - kept as a
 * lean tweak to the HR model rather than a parallel subsystem, per
 * explicit product decision. Wage = attendance_day x dailyRate, computed
 * separately from full Payroll (which permanent staff go through instead).
 */
@Getter
@Setter
@Entity
@Table(name = "employee_profile_contract")
@EntityListeners(AuditingEntityListener.class)
@Filter(name = "tenantFilter", condition = "tenant_id = :tenantId")
public class EmployeeProfileContract {

    @Id
    @Column(name = "employee_id")
    private UUID employeeId;

    @OneToOne(fetch = FetchType.LAZY)
    @MapsId
    @JoinColumn(name = "employee_id")
    private Employee employee;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "daily_rate")
    private BigDecimal dailyRate;

    @Column(name = "contractor_name")
    private String contractorName;

    @Column(name = "work_order_period_start")
    private LocalDate workOrderPeriodStart;

    @Column(name = "work_order_period_end")
    private LocalDate workOrderPeriodEnd;

    @Column(name = "license_ref")
    private String licenseRef;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;
}
