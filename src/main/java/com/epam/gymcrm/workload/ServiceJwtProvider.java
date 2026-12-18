package com.epam.gymcrm.workload;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

@Component
public class ServiceJwtProvider {

    private final SecretKey signingKey;
    private final String serviceSubject;
    private final long ttlSeconds;

    public ServiceJwtProvider(
            @Value("${workload.security.jwt-secret}") String secret,
            @Value("${spring.application.name:gym-crm}") String serviceSubject,
            @Value("${workload.security.jwt-ttl-seconds:300}") long ttlSeconds
    ) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("JWT secret must be at least 32 bytes long");
        }
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.serviceSubject = serviceSubject;
        this.ttlSeconds = ttlSeconds;
    }

    public String generateToken() {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(serviceSubject)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(ttlSeconds)))
                .signWith(signingKey)
                .compact();
    }
}
