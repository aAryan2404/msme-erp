package com.msmeerp.erp.persistent.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

/**
 * A fixed, tenant-agnostic catalogue shipped by the platform itself (e.g.
 * HR.ATTENDANCE.VIEW) - rows here are created by platform migrations/seed
 * data, never per-tenant, which is why this doesn't extend
 * TenantAwareEntity. No timestamps: the catalogue is expected to be edited
 * via versioned migrations, not runtime CRUD.
 */
@Getter
@Setter
@Entity
@Table(name = "permission")
public class Permission {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true)
    private String code;

    @Column(nullable = false)
    private String module;

    private String description;
}
