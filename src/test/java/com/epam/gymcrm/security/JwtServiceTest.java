package com.epam.gymcrm.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {

    private static final String SECRET =
            "Y2hhbmdlLW1lLWluLXByb2R1Y3Rpb24tZ3ltLWNybS1qd3Qtc2VjcmV0LWtleS0yNTYtYml0cw==";

    private BruteForceProtectionServiceTest.MutableClock clock;
    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        clock = new BruteForceProtectionServiceTest.MutableClock(Instant.parse("2026-01-01T10:00:00Z"));
        SecurityProperties properties = new SecurityProperties(
                new SecurityProperties.Jwt(SECRET, Duration.ofMinutes(30)),
                null,
                null
        );
        jwtService = new JwtService(properties, clock);
    }

    @Test
    void generateAndParseToken_roundTripsUsernameRolesAndUniqueJti() {
        String token1 = jwtService.generateToken("John.Smith", List.of(new SimpleGrantedAuthority("ROLE_TRAINEE")));
        String token2 = jwtService.generateToken("John.Smith", "ROLE_TRAINEE");

        JwtService.ParsedToken parsed1 = jwtService.parseToken(token1).orElseThrow();
        JwtService.ParsedToken parsed2 = jwtService.parseToken(token2).orElseThrow();

        assertEquals("John.Smith", parsed1.username());
        assertEquals(List.of("ROLE_TRAINEE"), parsed1.roles());
        assertEquals(Instant.parse("2026-01-01T10:30:00Z"), parsed1.expiresAt());
        assertNotEquals(parsed1.tokenId(), parsed2.tokenId());
        assertEquals(1800L, jwtService.expirationSeconds());
    }

    @Test
    void parseToken_rejectsExpiredTamperedAndMalformedTokens() {
        String token = jwtService.generateToken("John.Smith", "ROLE_TRAINEE");
        String tampered = token.substring(0, token.length() - 2) + "xx";

        assertEquals(Optional.empty(), jwtService.parseToken(tampered));
        assertEquals(Optional.empty(), jwtService.parseToken("not-a-jwt"));
        assertEquals(Optional.empty(), jwtService.parseToken(" "));
        assertEquals(Optional.empty(), jwtService.parseToken(null));

        clock.advance(Duration.ofMinutes(31));
        assertEquals(Optional.empty(), jwtService.parseToken(token));
    }

    @Test
    void constructor_rejectsBlankSecret() {
        SecurityProperties missingSecret = new SecurityProperties(
                new SecurityProperties.Jwt(" ", Duration.ofHours(1)),
                null,
                null
        );

        assertThrows(IllegalStateException.class, () -> new JwtService(missingSecret, clock));
    }

    @Test
    void securityProperties_appliesSafeDefaults() {
        SecurityProperties defaults = new SecurityProperties(null, null, null);
        assertEquals(Duration.ofHours(1), defaults.jwt().expiration());
        assertEquals(3, defaults.bruteForce().maxAttempts());
        assertEquals(Duration.ofMinutes(5), defaults.bruteForce().lockDuration());
        assertTrue(defaults.cors().allowedOrigins().contains("http://localhost:3000"));
    }
}
