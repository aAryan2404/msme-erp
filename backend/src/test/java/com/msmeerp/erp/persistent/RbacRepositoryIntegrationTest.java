package com.msmeerp.erp.persistent;

import static org.assertj.core.api.Assertions.assertThat;

import com.msmeerp.erp.AbstractIntegrationTest;
import com.msmeerp.erp.config.TenantContext;
import com.msmeerp.erp.persistent.entity.AppUser;
import com.msmeerp.erp.persistent.entity.Department;
import com.msmeerp.erp.persistent.entity.Permission;
import com.msmeerp.erp.persistent.entity.Plant;
import com.msmeerp.erp.persistent.entity.Role;
import com.msmeerp.erp.persistent.entity.Tenant;
import com.msmeerp.erp.persistent.entity.UserRole;
import com.msmeerp.erp.persistent.repository.AppUserRepository;
import com.msmeerp.erp.persistent.repository.DepartmentRepository;
import com.msmeerp.erp.persistent.repository.PermissionRepository;
import com.msmeerp.erp.persistent.repository.PlantRepository;
import com.msmeerp.erp.persistent.repository.RoleRepository;
import com.msmeerp.erp.persistent.repository.TenantRepository;
import com.msmeerp.erp.persistent.repository.UserRoleRepository;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Covers the RBAC entity graph added to close out the Phase 0 kernel: AppUser, Role/Permission, UserRole, Department. */
class RbacRepositoryIntegrationTest extends AbstractIntegrationTest {

    @Autowired private TenantRepository tenantRepository;
    @Autowired private PlantRepository plantRepository;
    @Autowired private AppUserRepository appUserRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private PermissionRepository permissionRepository;
    @Autowired private UserRoleRepository userRoleRepository;
    @Autowired private DepartmentRepository departmentRepository;

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void findByTenantIdAndUsername_returnsTheRightUser_evenWithTheSameUsernameInAnotherTenant() {
        // This lookup is the one deliberate exception to "let the tenant
        // filter handle it" (see AppUserRepository's javadoc) - it must
        // work correctly using ONLY the explicit tenantId, since it runs
        // during login before TenantContext exists. Never set
        // TenantContext in this test, to prove that.
        Tenant tenantA = saveTenant();
        Tenant tenantB = saveTenant();
        AppUser userA = saveAppUser(tenantA, "shared-username");
        AppUser userB = saveAppUser(tenantB, "shared-username");

        Optional<AppUser> foundInA = appUserRepository.findByTenantIdAndUsername(tenantA.getId(), "shared-username");
        Optional<AppUser> foundInB = appUserRepository.findByTenantIdAndUsername(tenantB.getId(), "shared-username");

        assertThat(foundInA).map(AppUser::getId).contains(userA.getId());
        assertThat(foundInB).map(AppUser::getId).contains(userB.getId());
    }

    @Test
    void role_permissions_roundTripThroughTheJoinTable() {
        Tenant tenant = saveTenant();
        Permission view = savePermission("HR.ATTENDANCE.VIEW");
        Permission edit = savePermission("HR.ATTENDANCE.EDIT");

        Role role = new Role();
        role.setTenantId(tenant.getId());
        role.setName("Plant Manager");
        role.setPermissions(Set.of(view, edit));
        Role saved = roleRepository.save(role);

        Role reloaded = roleRepository.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getPermissions())
                .extracting(Permission::getCode)
                .containsExactlyInAnyOrder("HR.ATTENDANCE.VIEW", "HR.ATTENDANCE.EDIT");
    }

    @Test
    void userRole_distinguishesTenantWideFromPlantScopedGrants() {
        Tenant tenant = saveTenant();
        Plant plant = savePlant(tenant);
        AppUser user = saveAppUser(tenant, "grantee");
        Role tenantAdmin = saveRole(tenant, "Tenant Admin");
        Role plantManager = saveRole(tenant, "Plant Manager");

        UserRole tenantWideGrant = new UserRole();
        tenantWideGrant.setTenantId(tenant.getId());
        tenantWideGrant.setUser(user);
        tenantWideGrant.setRole(tenantAdmin);
        userRoleRepository.save(tenantWideGrant);

        UserRole plantScopedGrant = new UserRole();
        plantScopedGrant.setTenantId(tenant.getId());
        plantScopedGrant.setUser(user);
        plantScopedGrant.setRole(plantManager);
        plantScopedGrant.setPlant(plant);
        userRoleRepository.save(plantScopedGrant);

        var grants = userRoleRepository.findByUserId(user.getId());

        assertThat(grants).hasSize(2);
        assertThat(grants)
                .filteredOn(g -> g.getRole().getId().equals(tenantAdmin.getId()))
                .singleElement()
                .satisfies(g -> assertThat(g.getPlant()).isNull());
        assertThat(grants)
                .filteredOn(g -> g.getRole().getId().equals(plantManager.getId()))
                .singleElement()
                .satisfies(g -> assertThat(g.getPlant().getId()).isEqualTo(plant.getId()));
    }

    @Test
    void department_isTenantIsolatedLikeEveryOtherTenantAwareEntity() {
        Tenant tenantA = saveTenant();
        Tenant tenantB = saveTenant();
        // Deliberately identical name in both tenants.
        Department deptA = saveDepartment(tenantA, "Finance");
        Department deptB = saveDepartment(tenantB, "Finance");

        TenantContext.setCurrentTenantId(tenantA.getId());
        assertThat(departmentRepository.findAll()).extracting(Department::getId).containsExactly(deptA.getId());

        TenantContext.setCurrentTenantId(tenantB.getId());
        assertThat(departmentRepository.findAll()).extracting(Department::getId).containsExactly(deptB.getId());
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

    private AppUser saveAppUser(Tenant tenant, String username) {
        AppUser user = new AppUser();
        user.setTenantId(tenant.getId());
        user.setUsername(username);
        user.setPasswordHash("bcrypt-hash");
        user.setStatus("ACTIVE");
        return appUserRepository.save(user);
    }

    private Permission savePermission(String code) {
        Permission permission = new Permission();
        // Not suffixed with a random id, unlike the other helpers here -
        // the join-table test asserts on these exact codes, and each
        // AbstractIntegrationTest run gets a fresh Postgres container
        // (see its javadoc), so there's no cross-run collision risk.
        permission.setCode(code);
        permission.setModule("HR");
        return permissionRepository.save(permission);
    }

    private Role saveRole(Tenant tenant, String name) {
        Role role = new Role();
        role.setTenantId(tenant.getId());
        role.setName(name);
        return roleRepository.save(role);
    }

    private Department saveDepartment(Tenant tenant, String name) {
        Department department = new Department();
        department.setTenantId(tenant.getId());
        department.setName(name);
        return departmentRepository.save(department);
    }
}
