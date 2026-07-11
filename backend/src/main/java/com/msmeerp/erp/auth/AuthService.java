package com.msmeerp.erp.auth;

import com.msmeerp.erp.auth.dto.LoginRequest;
import com.msmeerp.erp.auth.dto.LoginResponse;
import com.msmeerp.erp.persistent.entity.AppUser;
import com.msmeerp.erp.persistent.entity.Permission;
import com.msmeerp.erp.persistent.entity.Tenant;
import com.msmeerp.erp.persistent.repository.AppUserRepository;
import com.msmeerp.erp.persistent.repository.TenantRepository;
import com.msmeerp.erp.persistent.repository.UserRoleRepository;
import com.msmeerp.erp.security.JwtService;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The one place in the app that runs before TenantContext exists - every
 * lookup here has to name its tenant explicitly (see the comments on
 * AppUserRepository/UserRoleRepository) rather than relying on the
 * Hibernate tenant filter.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final TenantRepository tenantRepository;
    private final AppUserRepository appUserRepository;
    private final UserRoleRepository userRoleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    // Deliberately the same message for a wrong tenant slug, unknown
    // username, or wrong password, so a caller can't use response
    // differences to enumerate valid usernames or tenants.
    private static final String BAD_CREDENTIALS_MESSAGE = "Invalid tenant, username, or password";

    @Transactional
    public LoginResponse login(LoginRequest request) {
        Tenant tenant =
                tenantRepository
                        .findBySlug(request.tenantSlug())
                        .filter(t -> "ACTIVE".equals(t.getStatus()))
                        .orElseThrow(
                                () -> {
                                    log.warn(
                                            "Login rejected: unknown or inactive tenant slug='{}'",
                                            request.tenantSlug());
                                    return new BadCredentialsException(BAD_CREDENTIALS_MESSAGE);
                                });

        AppUser user =
                appUserRepository
                        .findByTenantIdAndUsername(tenant.getId(), request.username())
                        .filter(u -> "ACTIVE".equals(u.getStatus()))
                        .orElseThrow(
                                () -> {
                                    log.warn(
                                            "Login rejected: unknown or inactive user tenantId={} username='{}'",
                                            tenant.getId(), request.username());
                                    return new BadCredentialsException(BAD_CREDENTIALS_MESSAGE);
                                });

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            log.warn(
                    "Login rejected: bad password tenantId={} userId={} username='{}'",
                    tenant.getId(), user.getId(), user.getUsername());
            throw new BadCredentialsException(BAD_CREDENTIALS_MESSAGE);
        }

        List<String> authorities =
                userRoleRepository.findByUserId(user.getId()).stream()
                        .flatMap(userRole -> userRole.getRole().getPermissions().stream())
                        .map(Permission::getCode)
                        .distinct()
                        .toList();

        user.setLastLoginAt(OffsetDateTime.now());
        appUserRepository.save(user);

        String accessToken =
                jwtService.issueAccessToken(
                        user.getId(), tenant.getId(), user.getUsername(), authorities);

        log.info(
                "Login succeeded tenantId={} userId={} username='{}' authorityCount={}",
                tenant.getId(), user.getId(), user.getUsername(), authorities.size());

        return new LoginResponse(
                accessToken,
                "Bearer",
                jwtService.accessTokenTtlSeconds(),
                tenant.getId(),
                user.getId(),
                user.getUsername(),
                authorities);
    }
}
