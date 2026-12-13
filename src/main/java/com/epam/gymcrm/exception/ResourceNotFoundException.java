package com.epam.gymcrm.exception;

import org.springframework.http.HttpStatus;

/** Thrown when a profile, a training type or another requested resource does not exist. */
public class ResourceNotFoundException extends ApiException {

    public ResourceNotFoundException(String entity, String identifier) {
        super(HttpStatus.NOT_FOUND, entity + " '" + identifier + "' was not found");
    }
}
