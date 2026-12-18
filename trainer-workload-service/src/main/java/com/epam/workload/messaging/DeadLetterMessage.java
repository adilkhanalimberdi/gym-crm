package com.epam.workload.messaging;

import com.epam.workload.dto.TrainerWorkloadRequest;

import java.time.Instant;

public record DeadLetterMessage(
        String transactionId,
        String reason,
        Instant timestamp,
        TrainerWorkloadRequest payload
) {
}
