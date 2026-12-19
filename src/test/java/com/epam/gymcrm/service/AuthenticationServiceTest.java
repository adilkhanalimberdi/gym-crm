package com.epam.gymcrm.service;

import com.epam.gymcrm.dto.Credentials;
import com.epam.gymcrm.dto.response.LoginResponse;
import com.epam.gymcrm.exception.AccountLockedException;
import com.epam.gymcrm.exception.AuthenticationFailedException;
import com.epam.gymcrm.security.BruteForceProtectionService;
import com.epam.gymcrm.security.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceTest {

    private static final Credentials VALID = new Credentials("John.Smith", "secret");

    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private BruteForceProtectionService bruteForceProtectionService;
    @Mock
    private JwtService jwtService;
    @InjectMocks
    private AuthenticationService service;

    @Test
    void login_returnsBearerJwt_whenCredentialsMatch() {
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_TRAINEE"));
        var authenticated = UsernamePasswordAuthenticationToken.authenticated("John.Smith", null, authorities);
        when(authenticationManager.authenticate(any())).thenReturn(authenticated);
        when(jwtService.generateToken("John.Smith", authorities)).thenReturn("signed.jwt.token");
        when(jwtService.expirationSeconds()).thenReturn(3600L);

        LoginResponse response = service.login(VALID);

        assertEquals("signed.jwt.token", response.token());
        assertEquals("Bearer", response.tokenType());
        assertEquals(3600L, response.expiresIn());
    }

    @Test
    void login_throwsAuthenticationFailed_whenBadCredentials() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));

        assertThrows(AuthenticationFailedException.class, () -> service.login(VALID));
    }

    @Test
    void login_throwsAccountLockedWithRetryAfter_whenLocked() {
        when(authenticationManager.authenticate(any())).thenThrow(new LockedException("locked"));
        when(bruteForceProtectionService.remainingLockSeconds("John.Smith")).thenReturn(240L);

        AccountLockedException ex = assertThrows(AccountLockedException.class, () -> service.login(VALID));
        assertEquals(240L, ex.getRetryAfterSeconds());
    }
}
