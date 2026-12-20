package com.epam.gymcrm.security;

import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/** Stores revoked JWT IDs (jti) until their natural expiration so logged-out tokens cannot be reused. */
@Service
public class TokenBlacklistService {

    private final Clock clock;
    private final ConcurrentHashMap<String, Instant> revokedTokens = new ConcurrentHashMap<>();

    public TokenBlacklistService(Clock clock) {
        this.clock = clock;
    }

    public void blacklist(String tokenId, Instant expiresAt) {
        if (tokenId == null || tokenId.isBlank() || expiresAt == null) {
            return;
        }
        Instant now = clock.instant();
        pruneExpired(now);
        if (expiresAt.isAfter(now)) {
            revokedTokens.put(tokenId, expiresAt);
        }
    }

    public boolean isBlacklisted(String tokenId) {
        if (tokenId == null || tokenId.isBlank()) {
            return false;
        }
        Instant expiresAt = revokedTokens.get(tokenId);
        if (expiresAt == null) {
            return false;
        }
        if (!expiresAt.isAfter(clock.instant())) {
            revokedTokens.remove(tokenId, expiresAt);
            return false;
        }
        return true;
    }

    private void pruneExpired(Instant now) {
        revokedTokens.entrySet().removeIf(entry -> !entry.getValue().isAfter(now));
    }
}
