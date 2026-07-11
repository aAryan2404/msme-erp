package com.msmeerp.erp.persistent.repository;

import com.msmeerp.erp.persistent.entity.AppUser;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

    // Explicit tenantId predicate here is a deliberate exception to the
    // "let TenantFilterAspect handle it" convention (see EmployeeRepository):
    // this lookup runs during login, before the caller has a tenant to put
    // in TenantContext. The tenantId itself is already trusted at this
    // point - resolved from the tenant slug via TenantRepository - so this
    // is not a bypass of isolation, just the one path that necessarily runs
    // before it's set up.
    Optional<AppUser> findByTenantIdAndUsername(UUID tenantId, String username);
}
