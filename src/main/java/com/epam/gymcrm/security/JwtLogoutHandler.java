package com.epam.gymcrm.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.LogoutHandler;

/** Revokes the caller's Bearer JWT on logout by recording its token ID (jti) until expiration. */
@Slf4j
@RequiredArgsConstructor
public class JwtLogoutHandler implements LogoutHandler {

    private final JwtService jwtService;
    private final TokenBlacklistService tokenBlacklistService;

    @Override
    public void logout(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) {
        BearerTokenExtractor.extract(request)
                .flatMap(jwtService::parseToken)
                .ifPresent(parsed -> {
                    tokenBlacklistService.blacklist(parsed.tokenId(), parsed.expiresAt());
                    log.info("User '{}' logged out; JWT revoked", parsed.username());
                });
        SecurityContextHolder.clearContext();
    }
}
