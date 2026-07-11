package com.msmeerp.erp.persistent.repository;

import com.msmeerp.erp.persistent.entity.Employee;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmployeeRepository extends JpaRepository<Employee, UUID> {

    // No explicit tenant_id predicate here on purpose - TenantFilterAspect
    // enables the Hibernate tenantFilter before this runs, so every finder
    // on this repository is already scoped to TenantContext's current
    // tenant. Do not add "AndTenantId" query derivations here; that would
    // just duplicate what the filter already guarantees.
    List<Employee> findByEmployeeCode(String employeeCode);
}
