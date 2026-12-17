package com.epam.workload.dto;

public record ErrorResponse(
        String transactionId,
        int status,
        String error,
        String message
) {
}
