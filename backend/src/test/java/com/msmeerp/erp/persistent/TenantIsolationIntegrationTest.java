package com.msmeerp.erp.persistent;

import static org.assertj.core.api.Assertions.assertThat;

import com.msmeerp.erp.AbstractIntegrationTest;
import com.msmeerp.erp.config.TenantContext;
import com.msmeerp.erp.domain.EmploymentType;
import com.msmeerp.erp.persistent.entity.Employee;
import com.msmeerp.erp.persistent.entity.Plant;
import com.msmeerp.erp.persistent.entity.Tenant;
import com.msmeerp.erp.persistent.repository.EmployeeRepository;
import com.msmeerp.erp.persistent.repository.PlantRepository;
import com.msmeerp.erp.persistent.repository.TenantRepository;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Proves the core multi-tenancy guarantee that TenantAwareEntity's javadoc
 * claims: TenantFilterAspect enabling Hibernate's "tenantFilter" before
 * every repository call actually stops one tenant's queries from
 * returning another tenant's rows. This is the single most
 * safety-critical property of the whole platform, and before this test
 * suite had zero coverage - a regression here (e.g. someone removing the
 * @Aspect, or a new entity forgetting to extend TenantAwareEntity) would
 * previously have shipped silently.
 */
class TenantIsolationIntegrationTest extends AbstractIntegrationTest {

    @Autowired private TenantRepository tenantRepository;
    @Autowired private PlantRepository plantRepository;
    @Autowired private EmployeeRepository employeeRepository;

    @AfterEach
    void clearTenantContext() {
        // Defensive: a failed assertion mid-test must not leave a tenant
        // id set for whichever test runs next on this thread.
        TenantContext.clear();
    }

    @Test
    void findAll_onlyReturnsRowsForTheCurrentTenant() {
        Tenant tenantA = saveTenant();
        Tenant tenantB = saveTenant();
        Employee employeeA = saveEmployee(tenantA, savePlant(tenantA), "EMP-001");
        Employee employeeB = saveEmployee(tenantB, savePlant(tenantB), "EMP-001");

        TenantContext.setCurrentTenantId(tenantA.getId());
        assertThat(employeeRepository.findAll()).extracting(Employee::getId).containsExactly(employeeA.getId());

        TenantContext.setCurrentTenantId(tenantB.getId());
        assertThat(employeeRepository.findAll()).extracting(Employee::getId).containsExactly(employeeB.getId());
    }

    @Test
    void findByEmployeeCode_isScopedToTheCurrentTenant_evenWithTheSameCodeInBothTenants() {
        Tenant tenantA = saveTenant();
        Tenant tenantB = saveTenant();
        // Same employee_code in both tenants is legal - the unique
        // constraint is (tenant_id, employee_code), not global (see the
        // V1 migration comment on the employee table).
        Employee employeeA = saveEmployee(tenantA, savePlant(tenantA), "SHARED-CODE");
        Employee employeeB = saveEmployee(tenantB, savePlant(tenantB), "SHARED-CODE");

        TenantContext.setCurrentTenantId(tenantA.getId());
        assertThat(employeeRepository.findByEmployeeCode("SHARED-CODE"))
                .extracting(Employee::getId)
                .containsExactly(employeeA.getId());

        TenantContext.setCurrentTenantId(tenantB.getId());
        assertThat(employeeRepository.findByEmployeeCode("SHARED-CODE"))
                .extracting(Employee::getId)
                .containsExactly(employeeB.getId());
    }

    @Test
    void withNoTenantInContext_theFilterIsDisabled_soTenantRootOperationsSeeEverything() {
        // Documented fallback (see TenantFilterAspect's javadoc): a
        // request that hasn't authenticated yet, or a deliberate
        // tenant-root operation, must not be silently filtered to
        // nothing - that would be a different, equally bad, bug.
        Tenant tenantA = saveTenant();
        Tenant tenantB = saveTenant();
        Employee employeeA = saveEmployee(tenantA, savePlant(tenantA), "EMP-A");
        Employee employeeB = saveEmployee(tenantB, savePlant(tenantB), "EMP-B");

        TenantContext.clear();
        List<Employee> all = employeeRepository.findAll();
        assertThat(all).extracting(Employee::getId).contains(employeeA.getId(), employeeB.getId());
    }

    private Tenant saveTenant() {
        Tenant tenant = new Tenant();
        String slug = "tenant-" + UUID.randomUUID();
        tenant.setName(slug);
        tenant.setSlug(slug);
        tenant.setStatus("ACTIVE");
        tenant.setPlan("TRIAL");
        return tenantRepository.save(tenant);
    }

    private Plant savePlant(Tenant tenant) {
        Plant plant = new Plant();
        plant.setTenantId(tenant.getId());
        plant.setCode("MAIN");
        plant.setName("Main Plant");
        return plantRepository.save(plant);
    }

    private Employee saveEmployee(Tenant tenant, Plant plant, String employeeCode) {
        Employee employee = new Employee();
        employee.setTenantId(tenant.getId());
        employee.setPlant(plant);
        employee.setEmployeeCode(employeeCode);
        employee.setFirstName("Test");
        employee.setEmploymentType(EmploymentType.PERMANENT);
        employee.setStatus("ACTIVE");
        return employeeRepository.save(employee);
    }
}
