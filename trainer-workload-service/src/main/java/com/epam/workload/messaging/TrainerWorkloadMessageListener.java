package com.epam.workload.messaging;

import com.epam.workload.dto.TrainerWorkloadRequest;
import com.epam.workload.security.JwtTokenValidator;
import com.epam.workload.service.TrainerWorkloadService;
import com.epam.workload.web.logging.TransactionId;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Component
public class TrainerWorkloadMessageListener {

    private static final String BEARER_PREFIX = "Bearer ";

    private final TrainerWorkloadService workloadService;
    private final JwtTokenValidator jwtTokenValidator;
    private final Validator validator;
    private final JmsTemplate jmsTemplate;
    private final String dlqName;

    public TrainerWorkloadMessageListener(
            TrainerWorkloadService workloadService,
            JwtTokenValidator jwtTokenValidator,
            Validator validator,
            JmsTemplate jmsTemplate,
            @Value("${workload.jms.dlq:trainer.workload.dlq}") String dlqName
    ) {
        this.workloadService = workloadService;
        this.jwtTokenValidator = jwtTokenValidator;
        this.validator = validator;
        this.jmsTemplate = jmsTemplate;
        this.dlqName = dlqName;
    }

    @JmsListener(
            destination = "${workload.jms.queue:trainer.workload.queue}",
            containerFactory = "workloadJmsListenerContainerFactory"
    )
    public void onWorkloadMessage(
            @Payload TrainerWorkloadRequest request,
            @Header(name = TransactionId.HEADER, required = false) String incomingTransactionId,
            @Header(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader
    ) {
        String txId = (incomingTransactionId == null || incomingTransactionId.isBlank())
                ? UUID.randomUUID().toString()
                : incomingTransactionId;
        MDC.put(TransactionId.MDC_KEY, txId);
        try {
            log.info("Received JMS workload message for trainer '{}'",
                    request != null ? request.trainerUsername() : "null");

            if (!isAuthorized(authorizationHeader)) {
                routeToDlq(txId, "Missing or invalid JWT token on JMS message", request);
                return;
            }

            if (request == null) {
                routeToDlq(txId, "Workload message payload is null", null);
                return;
            }

            Set<ConstraintViolation<TrainerWorkloadRequest>> violations = validator.validate(request);
            if (!violations.isEmpty()) {
                String reason = violations.stream()
                        .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                        .sorted()
                        .collect(Collectors.joining("; "));
                routeToDlq(txId, "Validation failed: " + reason, request);
                return;
            }

            workloadService.processWorkload(request);
        } catch (Exception ex) {
            log.error("Failed to process JMS workload message: {}", ex.getMessage(), ex);
            routeToDlq(txId, "Processing error: " + ex.getMessage(), request);
        } finally {
            MDC.remove(TransactionId.MDC_KEY);
        }
    }

    private boolean isAuthorized(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith(BEARER_PREFIX)) {
            return false;
        }
        String token = authorizationHeader.substring(BEARER_PREFIX.length()).trim();
        return jwtTokenValidator.isValid(token);
    }

    private void routeToDlq(String transactionId, String reason, TrainerWorkloadRequest payload) {
        log.warn("Routing invalid JMS workload message to DLQ '{}': {}", dlqName, reason);
        DeadLetterMessage dlqMessage = new DeadLetterMessage(transactionId, reason, Instant.now(), payload);
        jmsTemplate.convertAndSend(dlqName, dlqMessage, message -> {
            message.setStringProperty(TransactionId.HEADER, transactionId);
            return message;
        });
    }
}
