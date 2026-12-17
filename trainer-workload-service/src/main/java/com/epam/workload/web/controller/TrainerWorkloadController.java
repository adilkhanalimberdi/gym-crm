package com.epam.workload.web.controller;

import com.epam.workload.dto.MonthlyWorkloadResponse;
import com.epam.workload.dto.TrainerWorkloadRequest;
import com.epam.workload.dto.TrainerWorkloadResponse;
import com.epam.workload.service.TrainerWorkloadService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/workloads")
@RequiredArgsConstructor
@Tag(name = "Trainer Workloads", description = "Record and query trainer monthly training summaries")
public class TrainerWorkloadController {

    private final TrainerWorkloadService workloadService;

    @PostMapping
    @Operation(summary = "Update trainer workload on training ADD or DELETE")
    @ApiResponse(responseCode = "200", description = "Workload updated")
    @ApiResponse(responseCode = "400", description = "Invalid workload payload")
    @ApiResponse(responseCode = "401", description = "Unauthorized")
    public ResponseEntity<Void> updateWorkload(@Valid @RequestBody TrainerWorkloadRequest request) {
        workloadService.processWorkload(request);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/search")
    @Operation(summary = "Search trainer workload summaries by first name and last name (indexed query)")
    @ApiResponse(responseCode = "200", description = "Matching trainer summaries returned")
    @ApiResponse(responseCode = "400", description = "Missing or blank name parameters")
    public ResponseEntity<java.util.List<TrainerWorkloadResponse>> searchByName(
            @RequestParam String firstName,
            @RequestParam String lastName
    ) {
        return ResponseEntity.ok(workloadService.searchByName(firstName, lastName));
    }

    @GetMapping("/{trainerUsername}")
    @Operation(summary = "Retrieve full yearly/monthly workload summary for a trainer")
    @ApiResponse(responseCode = "200", description = "Trainer workload summary returned")
    @ApiResponse(responseCode = "404", description = "Trainer not found")
    public ResponseEntity<TrainerWorkloadResponse> getTrainerWorkload(@PathVariable String trainerUsername) {
        return ResponseEntity.ok(workloadService.getTrainerWorkload(trainerUsername));
    }

    @GetMapping("/{trainerUsername}/summary")
    @Operation(summary = "Retrieve trainer training summary duration for a specific year and month")
    @ApiResponse(responseCode = "200", description = "Monthly workload summary returned")
    @ApiResponse(responseCode = "400", description = "Invalid year or month parameter")
    @ApiResponse(responseCode = "404", description = "Trainer not found")
    public ResponseEntity<MonthlyWorkloadResponse> getMonthlySummary(
            @PathVariable String trainerUsername,
            @RequestParam int year,
            @RequestParam int month
    ) {
        return ResponseEntity.ok(workloadService.getMonthlySummary(trainerUsername, year, month));
    }
}
