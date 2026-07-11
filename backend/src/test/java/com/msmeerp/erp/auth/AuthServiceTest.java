package com.msmeerp.erp.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.msmeerp.erp.auth.dto.LoginRequest;
import com.msmeerp.erp.auth.dto.LoginResponse;
import com.msmeerp.erp.persistent.entity.AppUser;
import com.msmeerp.erp.persistent.entity.Permission;
import com.msmeerp.erp.persistent.entity.Role;
import com.msmeerp.erp.persistent.entity.Tenant;
import com.msmeerp.erp.persistent.entity.UserRole;
import com.msmeerp.erp.persistent.repository.AppUserRepository;
import com.msmeerp.erp.persistent.repository.TenantRepository;
import com.msmeerp.erp.persistent.repository.UserRoleRepository;
import com.msmeerp.erp.security.JwtService;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * AuthService is the one place in the app that runs before TenantContext
 * exists (see its class javadoc), so these tests lean heavily on the
 * negative paths - a login endpoint's failure modes are its security
 * surface, not just its happy path.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String TENANT_SLUG = "acme-boxes";
    private static final String USERNAME = "priya";
    private static final String RAW_PASSWORD = "correct-horse-battery-staple";

    @Mock private TenantRepository tenantRepository;
    @Mock private AppUserRepository appUserRepository;
    @Mock private UserRoleRepository userRoleRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtService jwtService;

    private AuthService authService;
    private Tenant tenant;
    private AppUser user;

    @BeforeEach
    void setUp() {
        authService =
                new AuthService(tenantRepository, appUserRepository, userRoleRepository, passwordEncoder, jwtService);

        tenant = new Tenant();
        tenant.setId(UUID.randomUUID());
        tenant.setSlug(TENANT_SLUG);
        tenant.setStatus("ACTIVE");

        user = new AppUser();
        user.setId(UUID.randomUUID());
        user.setTenantId(tenant.getId());
        user.setUsername(USERNAME);
        user.setPasswordHash("bcrypt-hash");
        user.setStatus("ACTIVE");
    }

    private LoginRequest request() {
        return new LoginRequest(TENANT_SLUG, USERNAME, RAW_PASSWORD);
    }

    @Test
    void login_succeeds_andAggregatesDedupedPermissionCodesAcrossRoles() {
        when(tenantRepository.findBySlug(TENANT_SLUG)).thenReturn(Optional.of(tenant));
        when(appUserRepository.findByTenantIdAndUsername(tenant.getId(), USERNAME)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(RAW_PASSWORD, user.getPasswordHash())).thenReturn(true);

        Permission view = permission("HR.ATTENDANCE.VIEW");
        Permission edit = permission("HR.ATTENDANCE.EDIT");
        // Two role grants sharing one permission code - the result must be
        // deduplicated, not list HR.ATTENDANCE.VIEW twice.
        Role plantManager = role(Set.of(view, edit));
        Role viewerOnly = role(Set.of(view));
        when(userRoleRepository.findByUserId(user.getId()))
                .thenReturn(List.of(userRoleFor(plantManager), userRoleFor(viewerOnly)));

        when(jwtService.issueAccessToken(eq(user.getId()), eq(tenant.getId()), any(), any()))
                .thenReturn("signed.jwt.token");
        when(jwtService.accessTokenTtlSeconds()).thenReturn(28800L);

        LoginResponse response = authService.login(request());

        assertThat(response.accessToken()).isEqualTo("signed.jwt.token");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.tenantId()).isEqualTo(tenant.getId());
        assertThat(response.userId()).isEqualTo(user.getId());
        assertThat(response.username()).isEqualTo(USERNAME);
        assertThat(response.authorities()).containsExactlyInAnyOrder("HR.ATTENDANCE.VIEW", "HR.ATTENDANCE.EDIT");

        verify(appUserRepository).save(user);
        assertThat(user.getLastLoginAt()).isNotNull();
    }

    @Test
    void login_rejectsUnknownTenantSlug() {
        when(tenantRepository.findBySlug(TENANT_SLUG)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(request())).isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void login_rejectsInactiveTenant() {
        tenant.setStatus("SUSPENDED");
        when(tenantRepository.findBySlug(TENANT_SLUG)).thenReturn(Optional.of(tenant));

        assertThatThrownBy(() -> authService.login(request())).isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void login_rejectsUnknownUsername() {
        when(tenantRepository.findBySlug(TENANT_SLUG)).thenReturn(Optional.of(tenant));
        when(appUserRepository.findByTenantIdAndUsername(tenant.getId(), USERNAME)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(request())).isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void login_rejectsInactiveUser() {
        user.setStatus("DISABLED");
        when(tenantRepository.findBySlug(TENANT_SLUG)).thenReturn(Optional.of(tenant));
        when(appUserRepository.findByTenantIdAndUsername(tenant.getId(), USERNAME)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(request())).isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void login_rejectsWrongPassword() {
        when(tenantRepository.findBySlug(TENANT_SLUG)).thenReturn(Optional.of(tenant));
        when(appUserRepository.findByTenantIdAndUsername(tenant.getId(), USERNAME)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(RAW_PASSWORD, user.getPasswordHash())).thenReturn(false);

        assertThatThrownBy(() -> authService.login(request())).isInstanceOf(BadCredentialsException.class);
    }

    private static Permission permission(String code) {
        Permission permission = new Permission();
        permission.setId(UUID.randomUUID());
        permission.setCode(code);
        permission.setModule("HR");
        return permission;
    }

    private static Role role(Set<Permission> permissions) {
        Role role = new Role();
        role.setId(UUID.randomUUID());
        role.setName("Role-" + UUID.randomUUID());
        role.setPermissions(permissions);
        return role;
    }

    private UserRole userRoleFor(Role role) {
        UserRole userRole = new UserRole();
        userRole.setId(UUID.randomUUID());
        userRole.setTenantId(tenant.getId());
        userRole.setUser(user);
        userRole.setRole(role);
        return userRole;
    }
}
