package com.epam.gymcrm.security;

import com.epam.gymcrm.exception.OperationNotAllowedException;
import org.springframework.security.core.Authentication;

/** Resource-level ownership guard for authenticated REST endpoints. */
public final class SecurityAccess {

    private SecurityAccess() {
    }

    /** Ensures the authenticated caller matches the owner of the targeted profile/account. */
    public static String requireOwner(Authentication authentication, String owner) {
        String caller = authentication.getName();
        if (!caller.equals(owner)) {
            throw new OperationNotAllowedException("Users can only access their own data");
        }
        return caller;
    }
}
