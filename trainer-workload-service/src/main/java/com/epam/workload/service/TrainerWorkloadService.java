package com.epam.workload.service;

import com.epam.workload.dto.MonthSummary;
import com.epam.workload.dto.MonthlyWorkloadResponse;
import com.epam.workload.dto.TrainerWorkloadRequest;
import com.epam.workload.dto.TrainerWorkloadResponse;
import com.epam.workload.dto.YearSummary;
import com.epam.workload.model.TrainerWorkload;
import com.epam.workload.repository.TrainerWorkloadRepository;
import com.epam.workload.web.error.TrainerWorkloadNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class TrainerWorkloadService {

    private final TrainerWorkloadRepository repository;

    public void processWorkload(TrainerWorkloadRequest request) {
        log.info(
                "Processing {} workload event for trainer '{}' on {} ({} min)",
                request.actionType(),
                request.trainerUsername(),
                request.trainingDate(),
                request.trainingDuration()
        );
        TrainerWorkload updated = repository.applyUpdate(request);
        int year = request.trainingDate().getYear();
        int month = request.trainingDate().getMonthValue();
        log.info(
                "Completed {} workload event for trainer '{}': {}-{} summary is {} min",
                request.actionType(),
                updated.getTrainerUsername(),
                year,
                month,
                updated.getMonthlyDuration(year, month)
        );
    }

    public TrainerWorkloadResponse getTrainerWorkload(String trainerUsername) {
        log.debug("Looking up full workload summary for trainer '{}'", trainerUsername);
        TrainerWorkload workload = repository.findByUsername(trainerUsername)
                .orElseThrow(() -> new TrainerWorkloadNotFoundException(trainerUsername));
        return toResponse(workload);
    }

    public MonthlyWorkloadResponse getMonthlySummary(String trainerUsername, int year, int month) {
        if (month < 1 || month > 12) {
            throw new IllegalArgumentException("Month must be between 1 and 12");
        }
        log.debug("Looking up monthly workload summary for trainer '{}' ({}-{})", trainerUsername, year, month);
        TrainerWorkload workload = repository.findByUsername(trainerUsername)
                .orElseThrow(() -> new TrainerWorkloadNotFoundException(trainerUsername));
        int duration = workload.getMonthlyDuration(year, month);
        return new MonthlyWorkloadResponse(trainerUsername, year, month, duration);
    }

    public List<TrainerWorkloadResponse> searchByName(String firstName, String lastName) {
        if (firstName == null || firstName.isBlank() || lastName == null || lastName.isBlank()) {
            throw new IllegalArgumentException("Both firstName and lastName must be provided");
        }
        log.debug("Searching trainer workloads by firstName='{}', lastName='{}'", firstName, lastName);
        return repository.findByFirstNameAndLastName(firstName.trim(), lastName.trim()).stream()
                .map(this::toResponse)
                .toList();
    }

    private TrainerWorkloadResponse toResponse(TrainerWorkload workload) {
        List<YearSummary> years = workload.getYearlyWorkloads().entrySet().stream()
                .map(yearEntry -> new YearSummary(
                        yearEntry.getKey(),
                        yearEntry.getValue().entrySet().stream()
                                .map(monthEntry -> new MonthSummary(monthEntry.getKey(), monthEntry.getValue()))
                                .toList()
                ))
                .toList();

        return new TrainerWorkloadResponse(
                workload.getTrainerUsername(),
                workload.getTrainerFirstName(),
                workload.getTrainerLastName(),
                workload.isTrainerStatus(),
                years
        );
    }
}
