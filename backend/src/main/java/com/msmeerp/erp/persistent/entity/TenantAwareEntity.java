package com.msmeerp.erp.persistent.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Filter;
import org.hibernate.annotations.FilterDef;
import org.hibernate.annotations.ParamDef;

/**
 * Base for every entity that belongs to exactly one tenant.
 *
 * This is the whole isolation guarantee in one place: every subclass gets a
 * mandatory tenant_id column, and the "tenantFilter" Hibernate filter
 * (enabled per-request by TenantFilterAspect, using the tenant id resolved
 * into TenantContext) transparently adds `where tenant_id = :tenantId` to
 * every query Hibernate issues against it - callers never have to
 * remember to add that clause themselves, which is exactly the class of
 * bug that causes cross-tenant data leaks.
 *
 * Deliberately NOT applied to Tenant itself - that table IS the isolation
 * root, not a thing scoped by it.
 */
@Getter
@Setter
@MappedSuperclass
@FilterDef(name = "tenantFilter", parameters = @ParamDef(name = "tenantId", type = UUID.class))
@Filter(name = "tenantFilter", condition = "tenant_id = :tenantId")
public abstract class TenantAwareEntity extends BaseEntity {

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;
}
