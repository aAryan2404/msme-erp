package com.msmeerp.erp.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * JwtService is the trust boundary for the whole auth system (see its
 * class javadoc) - every claim JwtAuthenticationFilter later trusts has
 * to have actually passed through verify() here first, so the negative
 * cases (expired, tampered, garbage) matter at least as much as the
 * happy path.
 */
class JwtServiceTest {

    private static final String SECRET_A = randomBase64Secret();
    private static final String SECRET_B = randomBase64Secret();

    private final JwtService jwtService = new JwtService(SECRET_A, 60);

    @Test
    void issueThenVerify_roundTripsAllClaims() {
        UUID userId = UUID.randomUUID();
        UUID tenantId = UUID.randomUUID();
        List<String> authorities = List.of("HR.ATTENDANCE.VIEW", "HR.ATTENDANCE.EDIT");

        String token = jwtService.issueAccessToken(userId, tenantId, "priya", authorities);
        Claims claims = jwtService.verify(token);

        assertThat(jwtService.extractUserId(claims)).isEqualTo(userId);
        assertThat(jwtService.extractTenantId(claims)).isEqualTo(tenantId);
        assertThat(jwtService.extractUsername(claims)).isEqualTo("priya");
        assertThat(jwtService.extractAuthorities(claims)).containsExactlyInAnyOrderElementsOf(authorities);
    }

    @Test
    void accessTokenTtlSeconds_matchesConfiguredMinutes() {
        assertThat(new JwtService(SECRET_A, 8).accessTokenTtlSeconds()).isEqualTo(8 * 60L);
    }

    @Test
    void verify_rejectsAnExpiredToken() {
        JwtService alreadyExpired = new JwtService(SECRET_A, -1);
        String token = alreadyExpired.issueAccessToken(UUID.randomUUID(), UUID.randomUUID(), "u", List.of());

        assertThatThrownBy(() -> alreadyExpired.verify(token)).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void verify_rejectsATokenSignedWithADifferentKey() {
        JwtService issuer = new JwtService(SECRET_A, 60);
        JwtService verifier = new JwtService(SECRET_B, 60);
        String token = issuer.issueAccessToken(UUID.randomUUID(), UUID.randomUUID(), "u", List.of());

        assertThatThrownBy(() -> verifier.verify(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void verify_rejectsGarbageInput() {
        assertThatThrownBy(() -> jwtService.verify("not-a-jwt-at-all")).isInstanceOf(JwtException.class);
    }

    private static String randomBase64Secret() {
        byte[] key = new byte[32];
        new java.security.SecureRandom().nextBytes(key);
        return Base64.getEncoder().encodeToString(key);
    }
}
