package com.epam.workload.messaging;

import com.epam.workload.dto.ActionType;
import com.epam.workload.dto.TrainerWorkloadRequest;
import com.epam.workload.security.JwtTokenValidator;
import com.epam.workload.service.TrainerWorkloadService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.jms.core.MessagePostProcessor;
import org.springframework.jms.support.converter.MappingJackson2MessageConverter;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class TrainerWorkloadMessageListenerTest {

    private static final String SECRET = "test-jwt-secret-key-which-is-at-least-32-bytes-long";

    private TrainerWorkloadService workloadService;
    private JmsTemplate jmsTemplate;
    private TrainerWorkloadMessageListener listener;
    private String validBearer;

    @BeforeEach
    void setUp() {
        workloadService = mock(TrainerWorkloadService.class);
        jmsTemplate = mock(JmsTemplate.class);
        JwtTokenValidator tokenValidator = new JwtTokenValidator(SECRET);
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        listener = new TrainerWorkloadMessageListener(
                workloadService,
                tokenValidator,
                validator,
                jmsTemplate,
                "trainer.workload.dlq"
        );
        var key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        validBearer = "Bearer " + Jwts.builder()
                .subject("gym-crm")
                .issuedAt(new Date())
                .expiration(Date.from(Instant.now().plusSeconds(300)))
                .signWith(key)
                .compact();
    }

    @Test
    void processesValidAuthorizedMessage() {
        TrainerWorkloadRequest request = new TrainerWorkloadRequest(
                "Anna.Lee", "Anna", "Lee", true, LocalDate.of(2026, 6, 1), 60, ActionType.ADD
        );

        listener.onWorkloadMessage(request, "tx-100", validBearer);

        verify(workloadService).processWorkload(request);
        verify(jmsTemplate, never()).convertAndSend(eq("trainer.workload.dlq"), any(), any(MessagePostProcessor.class));
    }

    @Test
    void routesInvalidPayloadToDlq() {
        TrainerWorkloadRequest invalid = new TrainerWorkloadRequest(
                "", "Anna", "Lee", true, null, -5, ActionType.ADD
        );

        listener.onWorkloadMessage(invalid, "tx-101", validBearer);

        verify(workloadService, never()).processWorkload(any());
        verify(jmsTemplate).convertAndSend(eq("trainer.workload.dlq"), any(DeadLetterMessage.class), any(MessagePostProcessor.class));
    }

    @Test
    void routesUnauthorizedMessageToDlq() {
        TrainerWorkloadRequest request = new TrainerWorkloadRequest(
                "Anna.Lee", "Anna", "Lee", true, LocalDate.of(2026, 6, 1), 60, ActionType.ADD
        );

        listener.onWorkloadMessage(request, null, "Bearer invalid-token");

        verify(workloadService, never()).processWorkload(any());
        verify(jmsTemplate).convertAndSend(eq("trainer.workload.dlq"), any(DeadLetterMessage.class), any(MessagePostProcessor.class));
    }

    @Test
    void jmsConfigCreatesJsonConverter() {
        WorkloadJmsConfig config = new WorkloadJmsConfig();
        assertTrue(config.jacksonJmsMessageConverter() instanceof MappingJackson2MessageConverter);
    }
}
