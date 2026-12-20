package com.epam.gymcrm.web.controller;

import com.epam.gymcrm.dto.CreatedProfile;
import com.epam.gymcrm.dto.PageQuery;
import com.epam.gymcrm.dto.TrainerTrainingCriteria;
import com.epam.gymcrm.dto.request.RegisterTrainerRequest;
import com.epam.gymcrm.dto.request.UpdateTrainerRequest;
import com.epam.gymcrm.dto.response.RegistrationResponse;
import com.epam.gymcrm.dto.response.TrainerProfileResponse;
import com.epam.gymcrm.dto.response.TrainerTrainingResponse;
import com.epam.gymcrm.mapper.GymCrmMapper;
import com.epam.gymcrm.model.Trainer;
import com.epam.gymcrm.security.BearerTokenExtractor;
import com.epam.gymcrm.security.SecurityAccess;
import com.epam.gymcrm.service.TrainerService;
import com.epam.gymcrm.service.TrainingService;
import com.epam.gymcrm.web.OpenApiConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/trainers")
@RequiredArgsConstructor
@Tag(name = "Trainers", description = "Trainer profiles and trainings")
public class TrainerController {

    private final TrainerService trainerService;
    private final TrainingService trainingService;
    private final GymCrmMapper mapper;

    @PostMapping
    @Operation(summary = "Register a trainer",
            description = "Public endpoint. Creates a new profile with generated username and password and returns a Bearer JWT.")
    @ApiResponse(responseCode = "201", description = "Trainer created; generated credentials and Bearer JWT returned")
    @ApiResponse(responseCode = "400", description = "Validation failed")
    @ApiResponse(responseCode = "404", description = "The specialization does not exist")
    public ResponseEntity<RegistrationResponse> register(@Valid @RequestBody RegisterTrainerRequest request) {
        CreatedProfile<Trainer> created = trainerService.create(request);
        RegistrationResponse body = mapper.toRegistration(
                created.profile().getUser().getUsername(),
                created.rawPassword(),
                created.token()
        );
        return ResponseEntity.created(URI.create("/api/trainers/" + body.username()))
                .header(HttpHeaders.AUTHORIZATION, BearerTokenExtractor.BEARER_PREFIX + body.token())
                .body(body);
    }

    @GetMapping("/{username}")
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @Operation(summary = "Get a trainer profile",
            description = "Safe and idempotent. Callers can only read their own profile.")
    @ApiResponse(responseCode = "401", description = "Missing, invalid or revoked Bearer token")
    @ApiResponse(responseCode = "403", description = "The profile belongs to another user")
    public ResponseEntity<TrainerProfileResponse> getProfile(
            @PathVariable String username,
            Authentication authentication
    ) {
        var profile = trainerService.getProfile(SecurityAccess.requireOwner(authentication, username));
        return ResponseEntity.ok(mapper.toTrainerProfileResponse(profile));
    }

    @PutMapping("/{username}")
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @Operation(summary = "Update a trainer profile",
            description = "Idempotent. The username and the specialization cannot be changed.")
    @ApiResponse(responseCode = "400", description = "Validation failed")
    @ApiResponse(responseCode = "401", description = "Missing, invalid or revoked Bearer token")
    @ApiResponse(responseCode = "403", description = "The profile belongs to another user")
    public ResponseEntity<TrainerProfileResponse> update(
            @PathVariable String username,
            @Valid @RequestBody UpdateTrainerRequest request,
            Authentication authentication
    ) {
        var profile = trainerService.update(SecurityAccess.requireOwner(authentication, username), request);
        return ResponseEntity.ok(mapper.toTrainerProfileResponse(profile));
    }

    @GetMapping("/{username}/trainings")
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @Operation(summary = "List the trainings of a trainer",
            description = "Safe and idempotent. All filters are optional. The trainings are ordered by date.")
    @ApiResponse(responseCode = "400", description = "Invalid filter, for example periodFrom after periodTo")
    @ApiResponse(responseCode = "401", description = "Missing, invalid or revoked Bearer token")
    @ApiResponse(responseCode = "403", description = "The profile belongs to another user")
    public ResponseEntity<List<TrainerTrainingResponse>> getTrainings(
            @PathVariable String username,
            @Parameter(description = "First day of the period, inclusive")
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodFrom,
            @Parameter(description = "Last day of the period, inclusive")
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodTo,
            @Parameter(description = "First or last name of the trainee")
            @RequestParam(required = false) String traineeName,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication
    ) {
        var criteria = new TrainerTrainingCriteria(
                periodFrom,
                periodTo,
                traineeName
        );
        List<TrainerTrainingResponse> trainings = trainingService
                .getTrainerTrainings(
                        SecurityAccess.requireOwner(authentication, username),
                        criteria,
                        new PageQuery(page, size)
                )
                .stream()
                .map(mapper::toTrainerTrainingResponse)
                .toList();
        return ResponseEntity.ok(trainings);
    }
}
