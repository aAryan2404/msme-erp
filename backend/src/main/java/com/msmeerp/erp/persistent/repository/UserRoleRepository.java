package com.msmeerp.erp.persistent.repository;

import com.msmeerp.erp.persistent.entity.UserRole;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRoleRepository extends JpaRepository<UserRole, UUID> {

    // Same exception as AppUserRepository#findByTenantIdAndUsername: this
    // is used right after login (resolving the freshly-authenticated
    // user's effective roles/permissions to put in the JWT), before
    // TenantContext is populated for this request.
    List<UserRole> findByUserId(UUID userId);
}
