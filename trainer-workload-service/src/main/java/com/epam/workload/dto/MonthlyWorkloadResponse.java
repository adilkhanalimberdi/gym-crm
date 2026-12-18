package com.epam.workload.dto;

public record MonthlyWorkloadResponse(
        String trainerUsername,
        int year,
        int month,
        int trainingSummaryDuration
) {
}
