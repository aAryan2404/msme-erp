package com.msmeerp.erp.domain;

/**
 * v1 rule (AttendanceDayRollupCalculator): any punch activity that day with
 * positive total_hours -> PRESENT. HALF_DAY is a real future state (e.g.
 * total_hours below some plant-configurable threshold) but no threshold has
 * been specified yet, so it's declared here for schema completeness and
 * NOT produced by the rollup calculator yet - do not wire it in without an
 * actual product decision on the threshold. LEAVE/HOLIDAY are set by the
 * (not yet built) leave/holiday modules, not by the punch rollup.
 */
public enum AttendanceDayStatus {
    PRESENT,
    ABSENT,
    HALF_DAY,
    LEAVE,
    HOLIDAY
}
