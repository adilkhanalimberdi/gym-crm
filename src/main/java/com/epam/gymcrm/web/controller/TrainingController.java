package com.epam.gymcrm.web.controller;

import com.epam.gymcrm.dto.request.AddTrainingRequest;
import com.epam.gymcrm.service.TrainingService;
import com.epam.gymcrm.web.OpenApiConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/trainings")
@RequiredArgsConstructor
@Tag(name = "Trainings")
public class TrainingController {

    private final TrainingService trainingService;

    @PostMapping
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @Operation(summary = "Add a training",
            description = "Not idempotent: every call adds a training. Only the trainee or the trainer of the training "
                    + "can add it. Its type is the specialization of the trainer. Trainings cannot be changed or deleted.")
    @ApiResponse(responseCode = "400", description = "Validation failed")
    @ApiResponse(responseCode = "401", description = "Missing, invalid or revoked Bearer token")
    @ApiResponse(responseCode = "403", description = "The caller is neither the trainee nor the trainer")
    @ApiResponse(responseCode = "404", description = "The trainee or the trainer does not exist")
    public ResponseEntity<Void> addTraining(
            @Valid @RequestBody AddTrainingRequest request,
            Authentication authentication
    ) {
        trainingService.addTraining(authentication.getName(), request);
        return ResponseEntity.ok().build();
    }
}
