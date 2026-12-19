package com.epam.gymcrm.dto;

import org.springframework.lang.NonNull;

/**
 * Result of creating a trainee or trainer profile: carries the persisted profile, the one-time raw
 * password generated before hashing, and the initial Bearer JWT.
 */
public record CreatedProfile<T>(
        T profile,
        String rawPassword,
        String token
) {

    /** Sensitive values are omitted so they can never leak into logs. */
    @Override
    @NonNull
    public String toString() {
        return "CreatedProfile[profile=" + profile + "]";
    }
}
