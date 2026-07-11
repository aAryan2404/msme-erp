package com.msmeerp.erp.domain;

/**
 * Never sent by the client - AttendanceService derives this from the
 * employee's last punch that day (last was IN -> this one is OUT, and vice
 * versa), which is what makes multiple in/out pairs in a day (lunch, a
 * gate pass) work without the kiosk having to track state itself.
 */
public enum PunchType {
    IN,
    OUT
}
