package com.epam.gymcrm.dto.response;

import org.springframework.lang.NonNull;

/**
 * Generated credentials and initial Bearer JWT of a new profile; this is the only time the raw
 * password is returned.
 */
public record RegistrationResponse(
        String username,
        String password,
        String token
) {

    /** Sensitive values are omitted so they can never leak into logs. */
    @Override
    @NonNull
    public String toString() {
        return "RegistrationResponse[username=" + username + "]";
    }
}
