package com.epam.gymcrm.dto.request;

import jakarta.validation.constraints.NotBlank;
import org.springframework.lang.NonNull;

/** Credentials sent to obtain a Bearer JWT on login. */
public record LoginRequest(
        @NotBlank
        String username,

        @NotBlank
        String password
) {

    /** The password is deliberately left out so it can never leak into logs. */
    @Override
    @NonNull
    public String toString() {
        return "LoginRequest[username=" + username + "]";
    }
}
