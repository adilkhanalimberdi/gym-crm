package com.epam.gymcrm.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TokenBlacklistServiceTest {

    private BruteForceProtectionServiceTest.MutableClock clock;
    private TokenBlacklistService blacklistService;

    @BeforeEach
    void setUp() {
        clock = new BruteForceProtectionServiceTest.MutableClock(Instant.parse("2026-01-01T10:00:00Z"));
        blacklistService = new TokenBlacklistService(clock);
    }

    @Test
    void blacklistsTokenUntilExpiration_andPrunesAfterward() {
        Instant expiresAt = clock.instant().plus(Duration.ofMinutes(10));

        assertFalse(blacklistService.isBlacklisted("jti-1"));

        blacklistService.blacklist("jti-1", expiresAt);
        assertTrue(blacklistService.isBlacklisted("jti-1"));

        clock.advance(Duration.ofMinutes(10));
        assertFalse(blacklistService.isBlacklisted("jti-1"));
    }

    @Test
    void ignoresAlreadyExpiredOrInvalidEntries() {
        blacklistService.blacklist(null, clock.instant().plusSeconds(60));
        blacklistService.blacklist(" ", clock.instant().plusSeconds(60));
        blacklistService.blacklist("jti-old", clock.instant().minusSeconds(1));
        blacklistService.blacklist("jti-null-exp", null);

        assertFalse(blacklistService.isBlacklisted(null));
        assertFalse(blacklistService.isBlacklisted(" "));
        assertFalse(blacklistService.isBlacklisted("jti-old"));
        assertFalse(blacklistService.isBlacklisted("jti-null-exp"));
    }
}
