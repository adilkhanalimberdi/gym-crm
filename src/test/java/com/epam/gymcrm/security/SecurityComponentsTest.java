package com.epam.gymcrm.security;

import com.epam.gymcrm.exception.OperationNotAllowedException;
import com.epam.gymcrm.metrics.GymCrmMetrics;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationFailureLockedEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SecurityComponentsTest {

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void securityAccess_allowsOwnerAndDeniesOthers() {
        var auth = UsernamePasswordAuthenticationToken.authenticated("John.Smith", null, List.of());

        assertEquals("John.Smith", SecurityAccess.requireOwner(auth, "John.Smith"));
        assertThrows(OperationNotAllowedException.class, () -> SecurityAccess.requireOwner(auth, "Anna.Lee"));
    }

    @Test
    void bearerTokenExtractor_parsesOnlyNonBlankBearerHeaders() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        assertEquals(Optional.empty(), BearerTokenExtractor.extract(request));

        request.addHeader(HttpHeaders.AUTHORIZATION, "Basic abc");
        assertEquals(Optional.empty(), BearerTokenExtractor.extract(request));

        MockHttpServletRequest emptyBearer = new MockHttpServletRequest();
        emptyBearer.addHeader(HttpHeaders.AUTHORIZATION, "Bearer   ");
        assertEquals(Optional.empty(), BearerTokenExtractor.extract(emptyBearer));

        MockHttpServletRequest valid = new MockHttpServletRequest();
        valid.addHeader(HttpHeaders.AUTHORIZATION, "Bearer jwt.token.here");
        assertEquals(Optional.of("jwt.token.here"), BearerTokenExtractor.extract(valid));
    }

    @Test
    void bruteForceListener_forwardsSpringSecurityEvents() {
        BruteForceProtectionService protector = mock(BruteForceProtectionService.class);
        GymCrmMetrics metrics = mock(GymCrmMetrics.class);
        var listener = new BruteForceAuthenticationListener(protector, metrics);
        var auth = UsernamePasswordAuthenticationToken.unauthenticated("John.Smith", "pw");

        listener.onBadCredentials(new AuthenticationFailureBadCredentialsEvent(auth, new BadCredentialsException("bad")));
        verify(protector).recordFailedAttempt("John.Smith");
        verify(metrics).recordFailedAuthentication();

        listener.onLocked(new AuthenticationFailureLockedEvent(auth, new LockedException("locked")));
        verify(metrics, org.mockito.Mockito.times(2)).recordFailedAuthentication();

        listener.onSuccess(new AuthenticationSuccessEvent(auth));
        verify(protector).recordSuccessfulLogin("John.Smith");
        verify(metrics).recordSuccessfulAuthentication();
    }

    @Test
    void jwtFilter_authenticatesValidToken_andIgnoresBlacklistedLockedOrDeletedUsers() throws Exception {
        JwtService jwtService = mock(JwtService.class);
        TokenBlacklistService blacklist = mock(TokenBlacklistService.class);
        UserDetailsService uds = mock(UserDetailsService.class);
        var filter = new JwtAuthenticationFilter(jwtService, blacklist, uds);
        var parsed = new JwtService.ParsedToken("John.Smith", "jti-1", Instant.now().plusSeconds(60), List.of("ROLE_TRAINEE"));
        FilterChain chain = mock(FilterChain.class);

        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader(HttpHeaders.AUTHORIZATION, "Bearer good");
        when(jwtService.parseToken("good")).thenReturn(Optional.of(parsed));
        when(blacklist.isBlacklisted("jti-1")).thenReturn(false);
        when(uds.loadUserByUsername("John.Smith")).thenReturn(
                User.withUsername("John.Smith").password("h").roles("TRAINEE").build());

        filter.doFilter(req, new MockHttpServletResponse(), chain);
        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        assertEquals("John.Smith", SecurityContextHolder.getContext().getAuthentication().getName());

        SecurityContextHolder.clearContext();
        when(uds.loadUserByUsername("John.Smith")).thenReturn(
                User.withUsername("John.Smith").password("h").roles("TRAINEE").accountLocked(true).build());
        filter.doFilter(req, new MockHttpServletResponse(), chain);
        assertNull(SecurityContextHolder.getContext().getAuthentication());

        when(uds.loadUserByUsername("John.Smith")).thenThrow(new UsernameNotFoundException("gone"));
        filter.doFilter(req, new MockHttpServletResponse(), chain);
        assertNull(SecurityContextHolder.getContext().getAuthentication());

        when(blacklist.isBlacklisted("jti-1")).thenReturn(true);
        filter.doFilter(req, new MockHttpServletResponse(), chain);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void logoutHandlersAndErrorHandlers_writeExpectedStatusesAndJson() throws Exception {
        JwtService jwtService = mock(JwtService.class);
        TokenBlacklistService blacklist = mock(TokenBlacklistService.class);
        Instant exp = Instant.now().plusSeconds(120);
        when(jwtService.parseToken("tok")).thenReturn(Optional.of(
                new JwtService.ParsedToken("John.Smith", "jti-9", exp, List.of("ROLE_TRAINEE"))));

        var logoutHandler = new JwtLogoutHandler(jwtService, blacklist);
        MockHttpServletRequest logoutReq = new MockHttpServletRequest("POST", "/api/auth/logout");
        logoutReq.addHeader(HttpHeaders.AUTHORIZATION, "Bearer tok");
        logoutHandler.logout(logoutReq, new MockHttpServletResponse(), null);
        verify(blacklist).blacklist("jti-9", exp);

        var entryPoint = new RestAuthenticationEntryPoint(objectMapper);
        var logoutSuccess = new JwtLogoutSuccessHandler(entryPoint);

        MockHttpServletResponse okResp = new MockHttpServletResponse();
        logoutSuccess.onLogoutSuccess(
                logoutReq,
                okResp,
                UsernamePasswordAuthenticationToken.authenticated("John.Smith", null, List.of())
        );
        assertEquals(200, okResp.getStatus());

        MockHttpServletResponse unauthResp = new MockHttpServletResponse();
        logoutSuccess.onLogoutSuccess(logoutReq, unauthResp, null);
        assertEquals(401, unauthResp.getStatus());
        assertEquals("Bearer realm=\"gym-crm\"", unauthResp.getHeader(HttpHeaders.WWW_AUTHENTICATE));
        assertTrue(unauthResp.getContentAsString().contains("/api/auth/logout"));

        var deniedHandler = new RestAccessDeniedHandler(objectMapper);
        MockHttpServletResponse deniedResp = new MockHttpServletResponse();
        MockHttpServletRequest deniedReq = new MockHttpServletRequest("GET", "/api/trainees/Anna.Lee");
        deniedHandler.handle(deniedReq, deniedResp, new AccessDeniedException("denied"));
        assertEquals(403, deniedResp.getStatus());
        assertTrue(deniedResp.getContentAsString().contains("Access is denied"));
    }
}
