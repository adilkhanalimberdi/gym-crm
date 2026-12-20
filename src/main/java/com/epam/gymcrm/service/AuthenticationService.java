package com.epam.gymcrm.service;

import com.epam.gymcrm.dto.Credentials;
import com.epam.gymcrm.dto.response.LoginResponse;
import com.epam.gymcrm.exception.AccountLockedException;
import com.epam.gymcrm.exception.AuthenticationFailedException;
import com.epam.gymcrm.security.BruteForceProtectionService;
import com.epam.gymcrm.security.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;

/**
 * Authenticates username/password pairs through Spring Security's {@link AuthenticationManager},
 * enforces brute-force lockout responses, and issues Bearer JWTs.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthenticationService {

    private static final String TOKEN_TYPE = "Bearer";

    private final AuthenticationManager authenticationManager;
    private final BruteForceProtectionService bruteForceProtectionService;
    private final JwtService jwtService;

    public LoginResponse login(Credentials credentials) {
        try {
            Authentication authenticated = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(
                            credentials.username(),
                            credentials.password()
                    )
            );
            String token = jwtService.generateToken(
                    authenticated.getName(),
                    authenticated.getAuthorities()
            );
            log.info("User '{}' authenticated successfully", authenticated.getName());
            return new LoginResponse(token, TOKEN_TYPE, jwtService.expirationSeconds());
        } catch (LockedException ex) {
            long retryAfter = bruteForceProtectionService.remainingLockSeconds(credentials.username());
            log.warn("Blocked login for locked user '{}' ({}s remaining)", credentials.username(), retryAfter);
            throw new AccountLockedException(retryAfter);
        } catch (AuthenticationException ex) {
            log.warn("Authentication failed for username '{}'", credentials.username());
            throw new AuthenticationFailedException();
        }
    }
}
