package com.msmeerp.erp.persistent.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * One role grant to one user. plant is nullable, which is what makes RBAC
 * plant-aware: null = tenant-wide grant (e.g. Tenant Admin), a set value =
 * scoped to that one plant (e.g. "Plant Manager - Delhi" can't act on
 * Gurgaon's data). A user can hold several rows here at once.
 */
@Getter
@Setter
@Entity
@Table(name = "user_role")
public class UserRole extends TenantAwareCreatedOnlyEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "role_id", nullable = false)
    private Role role;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plant_id")
    private Plant plant;
}
