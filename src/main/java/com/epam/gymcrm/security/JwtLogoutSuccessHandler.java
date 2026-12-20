package com.epam.gymcrm.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;

import java.io.IOException;

/**
 * Completes stateless logout without redirects. Rejects unauthenticated logout requests with 401
 * JSON so logout requires a valid Bearer JWT like every other protected endpoint.
 */
@RequiredArgsConstructor
public class JwtLogoutSuccessHandler implements LogoutSuccessHandler {

    private final AuthenticationEntryPoint authenticationEntryPoint;

    @Override
    public void onLogoutSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) throws IOException {
        if (authentication == null) {
            try {
                authenticationEntryPoint.commence(
                        request,
                        response,
                        new InsufficientAuthenticationException("Authentication required")
                );
            } catch (jakarta.servlet.ServletException ex) {
                throw new IOException("Failed to write unauthorized logout response", ex);
            }
            return;
        }
        response.setStatus(HttpServletResponse.SC_OK);
    }
}
