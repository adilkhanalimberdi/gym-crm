package com.epam.gymcrm.exception;

import org.springframework.http.HttpStatus;

/** Thrown when an authenticated user tries to act on data that does not belong to them. */
public class OperationNotAllowedException extends ApiException {

    public OperationNotAllowedException(String message) {
        super(HttpStatus.FORBIDDEN, message);
    }
}
