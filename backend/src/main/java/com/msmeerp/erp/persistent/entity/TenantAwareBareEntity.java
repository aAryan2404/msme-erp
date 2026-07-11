package com.msmeerp.erp.persistent.entity;

import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Filter;

/**
 * TenantAwareEntity's counterpart for tables with no created_at/updated_at
 * columns at all - they track their own domain-specific timestamp instead
 * (biometric_enrollment.enrolled_at, qr_punch_token.issued_at, and
 * pin_attempt.attempted_at). Same reasoning as TenantAwareCreatedOnlyEntity:
 * mapping a created_at column the table doesn't have would fail loudly at
 * startup (ddl-auto=validate), which is far better than a silently-wrong
 * mapping - so this is its own shape rather than forcing one of the other
 * two bases to fit.
 */
@Getter
@Setter
@MappedSuperclass
@Filter(name = "tenantFilter", condition = "tenant_id = :tenantId")
public abstract class TenantAwareBareEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;
}
