package com.msmeerp.erp.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.msmeerp.erp.AbstractIntegrationTest;
import com.msmeerp.erp.auth.dto.LoginRequest;
import com.msmeerp.erp.auth.dto.LoginResponse;
import com.msmeerp.erp.auth.dto.MeResponse;
import com.msmeerp.erp.persistent.entity.AppUser;
import com.msmeerp.erp.persistent.entity.Permission;
import com.msmeerp.erp.persistent.entity.Role;
import com.msmeerp.erp.persistent.entity.Tenant;
import com.msmeerp.erp.persistent.entity.UserRole;
import com.msmeerp.erp.persistent.repository.AppUserRepository;
import com.msmeerp.erp.persistent.repository.PermissionRepository;
import com.msmeerp.erp.persistent.repository.RoleRepository;
import com.msmeerp.erp.persistent.repository.TenantRepository;
import com.msmeerp.erp.persistent.repository.UserRoleRepository;
import com.msmeerp.erp.web.ErrorResponse;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Exercises the whole HTTP stack for one full auth cycle: SecurityConfig's
 * filter chain, JwtAuthenticationFilter, AuthService, GlobalExceptionHandler,
 * and RestAuthenticationEntryPoint - not just AuthService in isolation
 * (that's AuthServiceTest's job).
 */
class AuthControllerIntegrationTest extends AbstractIntegrationTest {

    private static final String RAW_PASSWORD = "correct-horse-battery-staple";

    @Autowired private TestRestTemplate restTemplate;
    @Autowired private TenantRepository tenantRepository;
    @Autowired private AppUserRepository appUserRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private PermissionRepository permissionRepository;
    @Autowired private UserRoleRepository userRoleRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private String tenantSlug;
    private String username;

    @BeforeEach
    void seedTenantAndUser() {
        Tenant tenant = new Tenant();
        tenantSlug = "tenant-" + UUID.randomUUID();
        tenant.setName(tenantSlug);
        tenant.setSlug(tenantSlug);
        tenant.setStatus("ACTIVE");
        tenant.setPlan("TRIAL");
        tenantRepository.save(tenant);

        username = "priya-" + UUID.randomUUID();
        AppUser user = new AppUser();
        user.setTenantId(tenant.getId());
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(RAW_PASSWORD));
        user.setStatus("ACTIVE");
        appUserRepository.save(user);

        // permission.code is a global catalog value (system-wide, not
        // per-tenant), so it must be looked up rather than blindly
        // re-inserted - every @Test method in this class re-runs this
        // @BeforeEach against the same shared Testcontainers database with
        // no rollback between tests, and a second insert of the same code
        // violates permission_code_key.
        Permission permission = permissionRepository
                .findByCode("HR.ATTENDANCE.VIEW")
                .orElseGet(
                        () -> {
                            Permission p = new Permission();
                            p.setCode("HR.ATTENDANCE.VIEW");
                            p.setModule("HR");
                            return permissionRepository.save(p);
                        });

        Role role = new Role();
        role.setTenantId(tenant.getId());
        role.setName("Viewer");
        role.setPermissions(Set.of(permission));
        roleRepository.save(role);

        UserRole grant = new UserRole();
        grant.setTenantId(tenant.getId());
        grant.setUser(user);
        grant.setRole(role);
        userRoleRepository.save(grant);
    }

    @Test
    void login_withCorrectCredentials_returnsAccessTokenAndAggregatedAuthorities() {
        ResponseEntity<LoginResponse> response =
                restTemplate.postForEntity(
                        "/api/auth/login", new LoginRequest(tenantSlug, username, RAW_PASSWORD), LoginResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        LoginResponse body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.accessToken()).isNotBlank();
        assertThat(body.username()).isEqualTo(username);
        assertThat(body.authorities()).containsExactly("HR.ATTENDANCE.VIEW");
    }

    @Test
    void login_withWrongPassword_returns401WithErrorBody() {
        ResponseEntity<ErrorResponse> response =
                restTemplate.postForEntity(
                        "/api/auth/login", new LoginRequest(tenantSlug, username, "wrong-password"), ErrorResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().status()).isEqualTo(401);
        assertThat(response.getBody().path()).isEqualTo("/api/auth/login");
    }

    @Test
    void login_withUnknownTenant_returns401() {
        ResponseEntity<ErrorResponse> response =
                restTemplate.postForEntity(
                        "/api/auth/login",
                        new LoginRequest("no-such-tenant", username, RAW_PASSWORD),
                        ErrorResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void login_withBlankFields_returns400WithFieldErrors() {
        ResponseEntity<ErrorResponse> response =
                restTemplate.postForEntity("/api/auth/login", new LoginRequest("", "", ""), ErrorResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().fieldErrors()).containsKeys("tenantSlug", "username", "password");
    }

    @Test
    void me_withAValidToken_returnsThePrincipalItWasIssuedFor() {
        String token =
                restTemplate
                        .postForEntity(
                                "/api/auth/login",
                                new LoginRequest(tenantSlug, username, RAW_PASSWORD),
                                LoginResponse.class)
                        .getBody()
                        .accessToken();

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        ResponseEntity<MeResponse> response =
                restTemplate.exchange("/api/auth/me", HttpMethod.GET, new HttpEntity<>(headers), MeResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().username()).isEqualTo(username);
        assertThat(response.getBody().authorities()).containsExactly("HR.ATTENDANCE.VIEW");
    }

    @Test
    void me_withoutAToken_returns401ViaTheAuthenticationEntryPoint() {
        ResponseEntity<ErrorResponse> response = restTemplate.getForEntity("/api/auth/me", ErrorResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().path()).isEqualTo("/api/auth/me");
    }

    @Test
    void me_withAGarbageToken_returns401() {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth("this-is-not-a-real-jwt");
        ResponseEntity<ErrorResponse> response =
                restTemplate.exchange("/api/auth/me", HttpMethod.GET, new HttpEntity<>(headers), ErrorResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
