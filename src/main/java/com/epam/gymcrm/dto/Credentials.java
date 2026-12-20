package com.epam.gymcrm.dto;

import org.springframework.lang.NonNull;

/** Username and password pair used for profile creation and login. */
public record Credentials(
        String username,
        String password
) {

    /** The password is deliberately left out so it can never leak into logs. */
    @Override
    @NonNull
    public String toString() {
        return "Credentials[username=" + username + "]";
    }
}
