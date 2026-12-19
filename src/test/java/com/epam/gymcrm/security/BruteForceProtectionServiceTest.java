package com.epam.gymcrm.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BruteForceProtectionServiceTest {

    private MutableClock clock;
    private BruteForceProtectionService service;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-01-01T10:00:00Z"));
        SecurityProperties properties = new SecurityProperties(
                new SecurityProperties.Jwt("dGVzdC1zZWNyZXQta2V5LXRvLXNpZ24tand0LXRva2Vucy0yNTYtYml0cw==", Duration.ofHours(1)),
                new SecurityProperties.BruteForce(3, Duration.ofMinutes(5)),
                null
        );
        service = new BruteForceProtectionService(clock, properties);
    }

    @Test
    void doesNotLockBeforeMaxAttempts() {
        service.recordFailedAttempt("John.Smith");
        service.recordFailedAttempt("John.Smith");

        assertFalse(service.isLocked("John.Smith"));
        assertEquals(0L, service.remainingLockSeconds("John.Smith"));
    }

    @Test
    void locksForFiveMinutesOnThirdFailedAttempt_andUnlocksAfterFiveMinutes() {
        service.recordFailedAttempt("John.Smith");
        service.recordFailedAttempt("John.Smith");
        service.recordFailedAttempt("John.Smith");

        assertTrue(service.isLocked("John.Smith"));
        assertEquals(300L, service.remainingLockSeconds("John.Smith"));

        clock.advance(Duration.ofMinutes(4).plusSeconds(59));
        assertTrue(service.isLocked("John.Smith"));
        assertEquals(1L, service.remainingLockSeconds("John.Smith"));

        clock.advance(Duration.ofSeconds(1));
        assertFalse(service.isLocked("John.Smith"));
        assertEquals(0L, service.remainingLockSeconds("John.Smith"));
    }

    @Test
    void resetsAttemptCountAfterSuccessfulLogin() {
        service.recordFailedAttempt("John.Smith");
        service.recordFailedAttempt("John.Smith");
        service.recordSuccessfulLogin("John.Smith");

        service.recordFailedAttempt("John.Smith");
        service.recordFailedAttempt("John.Smith");
        assertFalse(service.isLocked("John.Smith"));

        service.recordFailedAttempt("John.Smith");
        assertTrue(service.isLocked("John.Smith"));
    }

    @Test
    void restartsCounterCleanlyAfterLockExpires() {
        for (int i = 0; i < 3; i++) {
            service.recordFailedAttempt("John.Smith");
        }
        assertTrue(service.isLocked("John.Smith"));

        clock.advance(Duration.ofMinutes(5));
        service.recordFailedAttempt("John.Smith");
        assertFalse(service.isLocked("John.Smith"));
    }

    @Test
    void ignoresNullOrBlankUsernames() {
        service.recordFailedAttempt(null);
        service.recordFailedAttempt("  ");
        service.recordSuccessfulLogin(null);
        assertFalse(service.isLocked(null));
        assertFalse(service.isLocked(" "));
        assertEquals(0L, service.remainingLockSeconds(null));
    }

    static final class MutableClock extends Clock {
        private Instant current;

        MutableClock(Instant initial) {
            this.current = initial;
        }

        void advance(Duration duration) {
            this.current = this.current.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }
}
