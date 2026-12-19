package com.epam.gymcrm.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/** Thrown when a user is temporarily blocked after repeated failed login attempts. */
@Getter
public class AccountLockedException extends ApiException {

    private final long retryAfterSeconds;

    public AccountLockedException(long retryAfterSeconds) {
        super(
                HttpStatus.LOCKED,
                "Account is temporarily locked due to too many failed login attempts. Try again later."
        );
        this.retryAfterSeconds = Math.max(1L, retryAfterSeconds);
    }
}
