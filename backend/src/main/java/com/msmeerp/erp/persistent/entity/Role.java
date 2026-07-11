package com.msmeerp.erp.persistent.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import java.util.HashSet;
import java.util.Set;
import lombok.Getter;
import lombok.Setter;

/**
 * A tenant-defined named bundle of permissions. The role_permission join
 * table carries no columns of its own beyond the two foreign keys, so it's
 * mapped as a plain @ManyToMany join table rather than a standalone entity.
 */
@Getter
@Setter
@Entity
@Table(name = "role")
public class Role extends TenantAwareCreatedOnlyEntity {

    @Column(nullable = false)
    private String name;

    private String description;

    // EAGER, deliberately: a role's permission set is small and is needed
    // essentially every time a role is loaded at all (RBAC checks always
    // need "what can this role do", never just the role's name). LAZY here
    // would throw LazyInitializationException the moment calling code
    // reads getPermissions() after the repository call that loaded the
    // Role returns, since each Spring Data repository call now runs in its
    // own short transaction (see TenantFilterAspect) rather than one
    // spanning a whole request.
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
            name = "role_permission",
            joinColumns = @JoinColumn(name = "role_id"),
            inverseJoinColumns = @JoinColumn(name = "permission_id"))
    private Set<Permission> permissions = new HashSet<>();
}
