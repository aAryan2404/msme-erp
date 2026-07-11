package com.msmeerp.erp.persistent.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;

/**
 * A registered kiosk/mobile device. Punches can only be accepted from a
 * device that exists here with status ACTIVE - flipping status is how a
 * lost/stolen/decommissioned kiosk gets revoked.
 *
 * registeredLat/registeredLng is the device's known install location, set
 * once at provisioning and only changed by an explicit admin action - not
 * live GPS captured per punch (a mounted kiosk doesn't move between
 * punches; see the migration comment for the full reasoning).
 */
@Getter
@Setter
@Entity
@Table(name = "device")
public class Device extends TenantAwareEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plant_id", nullable = false)
    private Plant plant;

    @Column(name = "device_uid", nullable = false)
    private String deviceUid;

    // KIOSK_TABLET / MOBILE
    @Column(name = "device_type", nullable = false)
    private String deviceType;

    @Column(name = "location_label")
    private String locationLabel;

    @Column(name = "registered_lat")
    private BigDecimal registeredLat;

    @Column(name = "registered_lng")
    private BigDecimal registeredLng;

    @Column(name = "has_biometric_reader", nullable = false)
    private boolean hasBiometricReader;

    @Column(name = "has_camera", nullable = false)
    private boolean hasCamera = true;

    @Column(nullable = false)
    private String status = "ACTIVE";

    @Column(name = "last_seen_at")
    private OffsetDateTime lastSeenAt;
}
