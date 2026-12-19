package com.epam.gymcrm.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks failed login attempts per username and locks the account for a configurable duration
 * (default: 3 consecutive failures -> 5 minutes lock).
 */
@Slf4j
@Service
public class BruteForceProtectionService {

    private final Clock clock;
    private final int maxAttempts;
    private final Duration lockDuration;
    private final ConcurrentHashMap<String, AttemptRecord> attempts = new ConcurrentHashMap<>();

    public BruteForceProtectionService(Clock clock, SecurityProperties properties) {
        this.clock = clock;
        this.maxAttempts = properties.bruteForce().maxAttempts();
        this.lockDuration = properties.bruteForce().lockDuration();
    }

    public void recordFailedAttempt(String username) {
        if (username == null || username.isBlank()) {
            return;
        }
        Instant now = clock.instant();
        AttemptRecord updated = attempts.compute(username, (key, existing) -> {
            int count = (existing == null || existing.isExpired(now)) ? 1 : existing.failures() + 1;
            if (count >= maxAttempts) {
                return new AttemptRecord(count, now.plus(lockDuration));
            }
            return new AttemptRecord(count, null);
        });
        if (updated.isLocked(now)) {
            log.warn(
                    "User '{}' reached {} failed login attempts and is locked for {} seconds",
                    username,
                    updated.failures(),
                    lockDuration.toSeconds()
            );
        } else {
            log.debug(
                    "Recorded failed login attempt {}/{} for user '{}'",
                    updated.failures(),
                    maxAttempts,
                    username
            );
        }
    }

    public void recordSuccessfulLogin(String username) {
        if (username == null || username.isBlank()) {
            return;
        }
        attempts.remove(username);
    }

    public boolean isLocked(String username) {
        if (username == null || username.isBlank()) {
            return false;
        }
        Instant now = clock.instant();
        AttemptRecord record = attempts.get(username);
        if (record == null) {
            return false;
        }
        if (record.isExpired(now)) {
            attempts.remove(username, record);
            return false;
        }
        return record.isLocked(now);
    }

    public long remainingLockSeconds(String username) {
        if (username == null || username.isBlank()) {
            return 0L;
        }
        Instant now = clock.instant();
        AttemptRecord record = attempts.get(username);
        if (record == null || !record.isLocked(now)) {
            return 0L;
        }
        long seconds = Duration.between(now, record.lockedUntil()).toSeconds();
        return Math.max(1L, seconds);
    }

    private record AttemptRecord(int failures, Instant lockedUntil) {
        boolean isLocked(Instant now) {
            return lockedUntil != null && now.isBefore(lockedUntil);
        }

        boolean isExpired(Instant now) {
            return lockedUntil != null && !now.isBefore(lockedUntil);
        }
    }
}
