package com.msmeerp.erp.domain;

/**
 * Drives conditional HR/payroll behaviour (e.g. leave accrual is skipped
 * for CONTRACT/DAILY_WAGE) - employment-type-specific data itself lives in
 * EmployeeProfilePermanent or EmployeeProfileContract, not on this enum.
 */
public enum EmploymentType {
    PERMANENT,
    CONTRACT,
    DAILY_WAGE,
    APPRENTICE
}
