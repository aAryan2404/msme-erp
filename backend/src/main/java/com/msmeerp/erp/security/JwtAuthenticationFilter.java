package com.msmeerp.erp.security;

import com.msmeerp.erp.config.TenantContext;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Replaces the old placeholder TenantResolvingFilter now that real auth
 * exists: resolves both "who is this" (Spring SecurityContext) and "which
 * tenant" (TenantContext, read by TenantFilterAspect) from ONE source - a
 * signed, server-verified JWT claim - rather than a forgeable client
 * header. A missing/invalid token simply leaves the request unauthenticated
 * here; SecurityConfig's authorizeHttpRequests rules are what actually
 * reject it (401/403), this filter never does that itself.
 *
 * Also stamps tenantId/userId into MDC (alongside the requestId
 * RequestIdFilter already put there) so every log line for the rest of
 * this request is attributable to a tenant and user without having to
 * pass them through every method signature - see logback-spring.xml for
 * the pattern that renders them.
 *
 * No @Order here deliberately - this filter's position is controlled
 * entirely by SecurityConfig's addFilterBefore(jwtAuthenticationFilter,
 * UsernamePasswordAuthenticationFilter.class), and its automatic
 * registration as a second, independent servlet-container filter is
 * explicitly disabled there (see disableAutomaticJwtFilterRegistration) -
 * an @Order here would be dead code implying a mechanism that no longer
 * applies.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String AUTH_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String MDC_TENANT_ID = "tenantId";
    private static final String MDC_USER_ID = "userId";

    private final JwtService jwtService;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        try {
            String header = request.getHeader(AUTH_HEADER);
            if (header != null && header.startsWith(BEARER_PREFIX)) {
                authenticate(header.substring(BEARER_PREFIX.length()));
            }
            filterChain.doFilter(request, response);
        } finally {
            // Always clear, even on error - this thread will be reused by
            // Tomcat for a future, possibly different-tenant, request.
            TenantContext.clear();
            SecurityContextHolder.clearContext();
            MDC.remove(MDC_TENANT_ID);
            MDC.remove(MDC_USER_ID);
        }
    }

    private void authenticate(String token) {
        Claims claims;
        try {
            claims = jwtService.verify(token);
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("Rejecting request with invalid bearer token: {}", e.getMessage());
            return;
        }

        var principal =
                new AuthenticatedPrincipal(
                        jwtService.extractUserId(claims),
                        jwtService.extractTenantId(claims),
                        jwtService.extractUsername(claims));

        List<String> authorities = jwtService.extractAuthorities(claims);
        var authoritiesList = authorities == null ? List.<String>of() : authorities;
        var authentication =
                new UsernamePasswordAuthenticationToken(
                        principal,
                        null,
                        authoritiesList.stream().map(SimpleGrantedAuthority::new).toList());
        SecurityContextHolder.getContext().setAuthentication(authentication);
        TenantContext.setCurrentTenantId(principal.tenantId());
        MDC.put(MDC_TENANT_ID, principal.tenantId().toString());
        MDC.put(MDC_USER_ID, principal.userId().toString());
    }
}
