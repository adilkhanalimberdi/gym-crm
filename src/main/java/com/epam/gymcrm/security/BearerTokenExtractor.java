package com.epam.gymcrm.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;

import java.util.Optional;

/** Extracts the raw JWT from an {@code Authorization: Bearer <token>} header. */
public final class BearerTokenExtractor {

    public static final String BEARER_PREFIX = "Bearer ";

    private BearerTokenExtractor() {
    }

    public static Optional<String> extract(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            return Optional.empty();
        }
        String token = header.substring(BEARER_PREFIX.length()).trim();
        return token.isEmpty() ? Optional.empty() : Optional.of(token);
    }
}
