package com.epam.gymcrm.dto.response;

import org.springframework.lang.NonNull;

/** Bearer JWT returned after a successful login. */
public record LoginResponse(
        String token,
        String tokenType,
        long expiresIn
) {

    /** The token is deliberately left out so it can never leak into logs. */
    @Override
    @NonNull
    public String toString() {
        return "LoginResponse[tokenType=" + tokenType + ", expiresIn=" + expiresIn + "]";
    }
}
