package com.msmeerp.erp.domain;

/**
 * Optional tag on a non-final OUT punch in a day - lets reporting later
 * distinguish "went home for the day" from "stepped out for lunch/a
 * material run", without which every OUT looks the same in the data.
 */
public enum PunchReason {
    LUNCH,
    GATE_PASS_MATERIAL,
    PERSONAL,
    SHIFT_END
}
