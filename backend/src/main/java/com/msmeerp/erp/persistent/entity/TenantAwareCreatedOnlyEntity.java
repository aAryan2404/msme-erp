package com.msmeerp.erp.persistent.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Filter;

/**
 * TenantAwareEntity's counterpart for tables shaped like CreatedOnlyEntity
 * (created_at only, no updated_at). Reuses the "tenantFilter" definition
 * registered once on TenantAwareEntity by name - filter defs are global to
 * the persistence unit, so they don't need to be redeclared here.
 */
@Getter
@Setter
@MappedSuperclass
@Filter(name = "tenantFilter", condition = "tenant_id = :tenantId")
public abstract class TenantAwareCreatedOnlyEntity extends CreatedOnlyEntity {

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;
}
