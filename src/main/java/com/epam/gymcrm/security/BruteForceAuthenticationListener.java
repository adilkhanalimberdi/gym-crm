package com.epam.gymcrm.security;

import com.epam.gymcrm.metrics.GymCrmMetrics;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationFailureLockedEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

/** Bridges Spring Security authentication events to brute-force tracking and authentication metrics. */
@Component
@RequiredArgsConstructor
public class BruteForceAuthenticationListener {

    private final BruteForceProtectionService bruteForceProtectionService;
    private final GymCrmMetrics metrics;

    @EventListener
    public void onBadCredentials(AuthenticationFailureBadCredentialsEvent event) {
        String username = event.getAuthentication().getName();
        bruteForceProtectionService.recordFailedAttempt(username);
        metrics.recordFailedAuthentication();
    }

    @EventListener
    public void onLocked(AuthenticationFailureLockedEvent event) {
        metrics.recordFailedAuthentication();
    }

    @EventListener
    public void onSuccess(AuthenticationSuccessEvent event) {
        String username = event.getAuthentication().getName();
        bruteForceProtectionService.recordSuccessfulLogin(username);
        metrics.recordSuccessfulAuthentication();
    }
}
