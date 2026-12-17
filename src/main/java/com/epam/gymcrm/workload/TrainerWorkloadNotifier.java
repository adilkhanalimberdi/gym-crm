package com.epam.gymcrm.workload;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class TrainerWorkloadNotifier {

    private final TrainerWorkloadFeignClient feignClient;

    @CircuitBreaker(name = "trainerWorkload", fallbackMethod = "handleWorkloadFailure")
    public void notifyWorkload(TrainerWorkloadRequest request) {
        log.info(
                "Sending {} workload event for trainer '{}' ({} min on {}) to trainer-workload-service",
                request.actionType(),
                request.trainerUsername(),
                request.trainingDuration(),
                request.trainingDate()
        );
        feignClient.updateWorkload(request);
        log.debug("Workload update acknowledged for trainer '{}'", request.trainerUsername());
    }

    @SuppressWarnings("unused")
    private void handleWorkloadFailure(TrainerWorkloadRequest request, Throwable cause) {
        log.warn(
                "Trainer workload service unavailable for {} event of trainer '{}' on {} ({} min); "
                        + "workload update was NOT recorded: {}",
                request.actionType(),
                request.trainerUsername(),
                request.trainingDate(),
                request.trainingDuration(),
                cause.getMessage()
        );
    }
}
