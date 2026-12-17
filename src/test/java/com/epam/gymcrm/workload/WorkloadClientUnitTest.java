package com.epam.gymcrm.workload;

import com.epam.gymcrm.web.logging.TransactionId;
import feign.RequestTemplate;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class WorkloadClientUnitTest {

    private static final String SECRET = "test-jwt-secret-key-which-is-at-least-32-bytes-long";

    @Test
    void serviceJwtProvider_generatesValidSignedToken() {
        ServiceJwtProvider provider = new ServiceJwtProvider(SECRET, "gym-crm", 300);
        String token = provider.generateToken();

        var claims = Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .build()
                .parseSignedClaims(token)
                .getPayload();

        assertEquals("gym-crm", claims.getSubject());
        assertNotNull(claims.getExpiration());
    }

    @Test
    void serviceJwtProvider_rejectsShortSecret() {
        assertThrows(IllegalArgumentException.class, () -> new ServiceJwtProvider("short", "gym-crm", 300));
    }

    @Test
    void workloadFeignConfig_attachesBearerJwtAndTransactionIdHeader() {
        ServiceJwtProvider provider = new ServiceJwtProvider(SECRET, "gym-crm", 300);
        WorkloadFeignConfig config = new WorkloadFeignConfig();
        var interceptor = config.workloadRequestInterceptor(provider);

        RequestTemplate template = new RequestTemplate();
        MDC.put(TransactionId.MDC_KEY, "tx-98765");
        try {
            interceptor.apply(template);
        } finally {
            MDC.remove(TransactionId.MDC_KEY);
        }

        assertTrue(template.headers().get(HttpHeaders.AUTHORIZATION).iterator().next().startsWith("Bearer "));
        assertEquals("tx-98765", template.headers().get(TransactionId.HEADER).iterator().next());
    }

    @Test
    void trainerWorkloadNotifier_delegatesToFeignClient() {
        TrainerWorkloadFeignClient feignClient = mock(TrainerWorkloadFeignClient.class);
        TrainerWorkloadNotifier notifier = new TrainerWorkloadNotifier(feignClient);
        TrainerWorkloadRequest request = new TrainerWorkloadRequest(
                "Anna.Lee", "Anna", "Lee", true, LocalDate.of(2026, 5, 1), 60, WorkloadActionType.ADD
        );

        notifier.notifyWorkload(request);

        verify(feignClient).updateWorkload(request);
    }
}
