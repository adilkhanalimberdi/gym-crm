package com.epam.gymcrm.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

/** Externalized configuration for JWT issuance, brute-force protection, and CORS. */
@ConfigurationProperties(prefix = "security")
public record SecurityProperties(
        Jwt jwt,
        BruteForce bruteForce,
        Cors cors
) {

    public SecurityProperties {
        if (jwt == null) {
            jwt = new Jwt(null, Duration.ofHours(1));
        }
        if (bruteForce == null) {
            bruteForce = new BruteForce(3, Duration.ofMinutes(5));
        }
        if (cors == null) {
            cors = new Cors(
                    List.of("http://localhost:3000", "http://localhost:8080"),
                    List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"),
                    List.of("Authorization", "Content-Type", "X-Transaction-Id"),
                    List.of("Authorization", "X-Transaction-Id"),
                    true,
                    3600L
            );
        }
    }

    public record Jwt(
            String secret,
            Duration expiration
    ) {
        public Jwt {
            if (expiration == null || expiration.isNegative() || expiration.isZero()) {
                expiration = Duration.ofHours(1);
            }
        }
    }

    public record BruteForce(
            int maxAttempts,
            Duration lockDuration
    ) {
        public BruteForce {
            if (maxAttempts <= 0) {
                maxAttempts = 3;
            }
            if (lockDuration == null || lockDuration.isNegative() || lockDuration.isZero()) {
                lockDuration = Duration.ofMinutes(5);
            }
        }
    }

    public record Cors(
            List<String> allowedOrigins,
            List<String> allowedMethods,
            List<String> allowedHeaders,
            List<String> exposedHeaders,
            boolean allowCredentials,
            long maxAge
    ) {
    }
}
