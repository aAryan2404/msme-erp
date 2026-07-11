package com.msmeerp.erp.persistent.entity;

import com.msmeerp.erp.domain.PunchMethod;
import com.msmeerp.erp.domain.PunchReason;
import com.msmeerp.erp.domain.PunchType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;

/**
 * The raw event - never edited after insert. capturedAt (device-local
 * clock, set by the kiosk) vs receivedAt (server clock, defaulted by the
 * DB) is deliberately two different columns: a large gap between them is an
 * anomaly signal (offline queue delay, or clock tampering), not something
 * to silently collapse into one timestamp. Deliberately no lat/lng here -
 * see Device.registeredLat/Lng for why GPS lives on the device, not the
 * punch.
 */
@Getter
@Setter
@Entity
@Table(name = "attendance_punch")
public class AttendancePunch extends TenantAwareCreatedOnlyEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plant_id", nullable = false)
    private Plant plant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "device_id", nullable = false)
    private Device device;

    @Enumerated(EnumType.STRING)
    @Column(name = "punch_type", nullable = false)
    private PunchType punchType;

    @Enumerated(EnumType.STRING)
    @Column(name = "punch_method", nullable = false)
    private PunchMethod punchMethod;

    @Enumerated(EnumType.STRING)
    @Column(name = "punch_reason")
    private PunchReason punchReason;

    @Column(name = "captured_at", nullable = false)
    private OffsetDateTime capturedAt;

    @Column(name = "received_at", nullable = false)
    private OffsetDateTime receivedAt;

    @Column(name = "photo_url")
    private String photoUrl;

    @Column(name = "match_score")
    private BigDecimal matchScore;

    @Column(name = "sync_status", nullable = false)
    private String syncStatus = "SYNCED";
}
