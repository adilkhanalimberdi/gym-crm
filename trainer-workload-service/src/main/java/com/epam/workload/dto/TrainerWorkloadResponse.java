package com.epam.workload.dto;

import java.util.List;

public record TrainerWorkloadResponse(
        String trainerUsername,
        String trainerFirstName,
        String trainerLastName,
        boolean trainerStatus,
        List<YearSummary> years
) {
}
