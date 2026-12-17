package com.epam.gymcrm.workload;

import com.epam.gymcrm.web.logging.TransactionId;
import feign.RequestTemplate;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.jms.Message;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.jms.UncategorizedJmsException;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.jms.core.MessagePostProcessor;
import org.springframework.jms.support.converter.MappingJackson2MessageConverter;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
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
    void workloadJmsConfig_createsJsonMessageConverter() {
        WorkloadJmsConfig config = new WorkloadJmsConfig();
        assertTrue(config.jacksonJmsMessageConverter() instanceof MappingJackson2MessageConverter);
    }

    @Test
    void trainerWorkloadNotifier_sendsJmsMessageWithJwtAndTransactionId() throws Exception {
        JmsTemplate jmsTemplate = mock(JmsTemplate.class);
        ServiceJwtProvider jwtProvider = new ServiceJwtProvider(SECRET, "gym-crm", 300);
        TrainerWorkloadNotifier notifier = new TrainerWorkloadNotifier(
                jmsTemplate,
                jwtProvider,
                "trainer.workload.queue"
        );
        TrainerWorkloadRequest request = new TrainerWorkloadRequest(
                "Anna.Lee", "Anna", "Lee", true, LocalDate.of(2026, 5, 1), 60, WorkloadActionType.ADD
        );

        MDC.put(TransactionId.MDC_KEY, "tx-jms-1");
        try {
            notifier.notifyWorkload(request);
        } finally {
            MDC.remove(TransactionId.MDC_KEY);
        }

        ArgumentCaptor<MessagePostProcessor> processorCaptor = ArgumentCaptor.forClass(MessagePostProcessor.class);
        verify(jmsTemplate).convertAndSend(eq("trainer.workload.queue"), eq(request), processorCaptor.capture());

        Message jmsMessage = mock(Message.class);
        processorCaptor.getValue().postProcessMessage(jmsMessage);
        verify(jmsMessage).setStringProperty(eq(HttpHeaders.AUTHORIZATION), any(String.class));
        verify(jmsMessage).setStringProperty(TransactionId.HEADER, "tx-jms-1");
    }

    @Test
    void trainerWorkloadNotifier_handlesJmsFailureGracefully() {
        JmsTemplate jmsTemplate = mock(JmsTemplate.class);
        ServiceJwtProvider jwtProvider = new ServiceJwtProvider(SECRET, "gym-crm", 300);
        doThrow(new UncategorizedJmsException("broker down")).when(jmsTemplate)
                .convertAndSend(any(String.class), any(), any(MessagePostProcessor.class));

        TrainerWorkloadNotifier notifier = new TrainerWorkloadNotifier(
                jmsTemplate,
                jwtProvider,
                "trainer.workload.queue"
        );
        TrainerWorkloadRequest request = new TrainerWorkloadRequest(
                "Anna.Lee", "Anna", "Lee", true, LocalDate.of(2026, 5, 1), 60, WorkloadActionType.ADD
        );

        assertDoesNotThrow(() -> notifier.notifyWorkload(request));
    }
}
