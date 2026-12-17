package com.epam.gymcrm.workload;

import com.epam.gymcrm.web.logging.TransactionId;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.jms.JmsException;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class TrainerWorkloadNotifier {

    private final JmsTemplate jmsTemplate;
    private final ServiceJwtProvider jwtProvider;
    private final String workloadQueue;

    public TrainerWorkloadNotifier(
            JmsTemplate jmsTemplate,
            ServiceJwtProvider jwtProvider,
            @Value("${workload.jms.queue:trainer.workload.queue}") String workloadQueue
    ) {
        this.jmsTemplate = jmsTemplate;
        this.jwtProvider = jwtProvider;
        this.workloadQueue = workloadQueue;
    }

    public void notifyWorkload(TrainerWorkloadRequest request) {
        log.info(
                "Publishing {} workload event for trainer '{}' ({} min on {}) to queue '{}'",
                request.actionType(),
                request.trainerUsername(),
                request.trainingDuration(),
                request.trainingDate(),
                workloadQueue
        );
        try {
            String transactionId = TransactionId.current();
            String token = "Bearer " + jwtProvider.generateToken();
            jmsTemplate.convertAndSend(workloadQueue, request, message -> {
                message.setStringProperty(HttpHeaders.AUTHORIZATION, token);
                if (transactionId != null && !transactionId.isBlank()) {
                    message.setStringProperty(TransactionId.HEADER, transactionId);
                }
                return message;
            });
            log.debug("Workload event published for trainer '{}'", request.trainerUsername());
        } catch (JmsException ex) {
            log.warn(
                    "Failed to publish {} workload event for trainer '{}' to queue '{}': {}",
                    request.actionType(),
                    request.trainerUsername(),
                    workloadQueue,
                    ex.getMessage()
            );
        }
    }
}
