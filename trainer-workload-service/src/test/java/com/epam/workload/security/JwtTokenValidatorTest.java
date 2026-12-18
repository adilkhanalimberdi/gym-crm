package com.epam.workload.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtTokenValidatorTest {

    private static final String SECRET = "test-jwt-secret-key-which-is-at-least-32-bytes-long";

    @Test
    void rejectsShortSecret() {
        assertThrows(IllegalArgumentException.class, () -> new JwtTokenValidator("too-short"));
    }

    @Test
    void validatesSignedTokenAndRejectsInvalidOrExpiredTokens() {
        JwtTokenValidator validator = new JwtTokenValidator(SECRET);
        var key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));

        String validToken = Jwts.builder()
                .subject("gym-crm")
                .issuedAt(new Date())
                .expiration(Date.from(Instant.now().plusSeconds(300)))
                .signWith(key)
                .compact();

        String expiredToken = Jwts.builder()
                .subject("gym-crm")
                .issuedAt(Date.from(Instant.now().minusSeconds(600)))
                .expiration(Date.from(Instant.now().minusSeconds(60)))
                .signWith(key)
                .compact();

        assertTrue(validator.isValid(validToken));
        assertFalse(validator.isValid(expiredToken));
        assertFalse(validator.isValid("not-a-jwt"));
        assertFalse(validator.isValid(""));
        assertFalse(validator.isValid(null));
    }
}
