package com.epam.gymcrm.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Issues and validates HS256 Bearer JWTs with unique token IDs (jti) for logout revocation. */
@Slf4j
@Service
public class JwtService {

    private static final String ROLES_CLAIM = "roles";

    private final SecretKey signingKey;
    private final Duration expiration;
    private final Clock clock;

    public JwtService(SecurityProperties properties, Clock clock) {
        String secret = properties.jwt().secret();
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("security.jwt.secret must be configured");
        }
        byte[] keyBytes = Decoders.BASE64.decode(secret);
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        this.expiration = properties.jwt().expiration();
        this.clock = clock;
    }

    public String generateToken(String username, String role) {
        return generateTokenWithRoles(username, List.of(role));
    }

    public String generateToken(String username, Collection<? extends GrantedAuthority> authorities) {
        List<String> roles = authorities.stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
        return generateTokenWithRoles(username, roles);
    }

    private String generateTokenWithRoles(String username, List<String> roles) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(expiration);
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(username)
                .claim(ROLES_CLAIM, roles)
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    public Optional<ParsedToken> parseToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .clock(() -> Date.from(clock.instant()))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            String username = claims.getSubject();
            String tokenId = claims.getId();
            Date exp = claims.getExpiration();
            if (username == null || username.isBlank() || tokenId == null || exp == null) {
                return Optional.empty();
            }
            @SuppressWarnings("unchecked")
            List<String> roles = claims.get(ROLES_CLAIM, List.class);
            return Optional.of(new ParsedToken(
                    username,
                    tokenId,
                    exp.toInstant(),
                    roles == null ? List.of() : List.copyOf(roles)
            ));
        } catch (JwtException | IllegalArgumentException ex) {
            log.debug("Rejected invalid or expired JWT: {}", ex.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    public long expirationSeconds() {
        return expiration.toSeconds();
    }

    public record ParsedToken(
            String username,
            String tokenId,
            Instant expiresAt,
            List<String> roles
    ) {
    }
}
