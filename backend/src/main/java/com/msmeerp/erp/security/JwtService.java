package com.msmeerp.erp.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import javax.crypto.SecretKey;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Issues and verifies signed access tokens. This is the trust boundary the
 * rest of the app relies on: JwtAuthenticationFilter only ever populates
 * TenantContext/SecurityContext from claims that passed verifyWith(key)
 * here, never from anything client-supplied and unverified (that was the
 * whole problem with the old X-Tenant-Id header placeholder).
 *
 * Never logs a token or the signing key, only ids - a log line is a much
 * lower-trust destination than the token/key themselves.
 */
@Slf4j
@Component
public class JwtService {

    private static final String CLAIM_TENANT_ID = "tenantId";
    private static final String CLAIM_USERNAME = "username";
    private static final String CLAIM_AUTHORITIES = "authorities";

    private final SecretKey key;
    private final Duration accessTokenTtl;

    public JwtService(
            @Value("${app.jwt.secret}") String base64Secret,
            @Value("${app.jwt.access-token-ttl-minutes:480}") long accessTokenTtlMinutes) {
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(base64Secret));
        this.accessTokenTtl = Duration.ofMinutes(accessTokenTtlMinutes);
    }

    public long accessTokenTtlSeconds() {
        return accessTokenTtl.toSeconds();
    }

    public String issueAccessToken(
            UUID userId, UUID tenantId, String username, Collection<String> authorities) {
        Instant now = Instant.now();
        String token =
                Jwts.builder()
                        .subject(userId.toString())
                        .claim(CLAIM_TENANT_ID, tenantId.toString())
                        .claim(CLAIM_USERNAME, username)
                        .claim(CLAIM_AUTHORITIES, List.copyOf(authorities))
                        .issuedAt(Date.from(now))
                        .expiration(Date.from(now.plus(accessTokenTtl)))
                        .signWith(key, Jwts.SIG.HS256)
                        .compact();
        log.debug(
                "Issued access token userId={} tenantId={} expiresAt={}",
                userId, tenantId, now.plus(accessTokenTtl));
        return token;
    }

    /** Throws JwtException (expired/malformed/bad signature) - callers must not treat that as authenticated. */
    public Claims verify(String token) throws JwtException {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }

    public UUID extractTenantId(Claims claims) {
        return UUID.fromString(claims.get(CLAIM_TENANT_ID, String.class));
    }

    public UUID extractUserId(Claims claims) {
        return UUID.fromString(claims.getSubject());
    }

    public String extractUsername(Claims claims) {
        return claims.get(CLAIM_USERNAME, String.class);
    }

    @SuppressWarnings("unchecked")
    public List<String> extractAuthorities(Claims claims) {
        return (List<String>) claims.get(CLAIM_AUTHORITIES, List.class);
    }
}
