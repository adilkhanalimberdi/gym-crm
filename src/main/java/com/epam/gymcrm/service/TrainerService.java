package com.epam.gymcrm.service;

import com.epam.gymcrm.dao.TraineeDao;
import com.epam.gymcrm.dao.TrainerDao;
import com.epam.gymcrm.dao.TrainingTypeDao;
import com.epam.gymcrm.dto.CreatedProfile;
import com.epam.gymcrm.dto.Credentials;
import com.epam.gymcrm.dto.TrainerProfile;
import com.epam.gymcrm.dto.request.RegisterTrainerRequest;
import com.epam.gymcrm.dto.request.UpdateTrainerRequest;
import com.epam.gymcrm.exception.ResourceNotFoundException;
import com.epam.gymcrm.mapper.GymCrmMapper;
import com.epam.gymcrm.metrics.GymCrmMetrics;
import com.epam.gymcrm.model.Trainer;
import com.epam.gymcrm.model.TrainingType;
import com.epam.gymcrm.security.GymUserDetailsService;
import com.epam.gymcrm.security.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Trainer use cases. Authentication is enforced by Spring Security before protected endpoints reach
 * this service; {@link #create} stores the salted BCrypt hash and issues an initial Bearer JWT.
 */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class TrainerService {

    private final TrainerDao trainerDao;
    private final TraineeDao traineeDao;
    private final TrainingTypeDao trainingTypeDao;
    private final UsernameGenerator usernameGenerator;
    private final PasswordGenerator passwordGenerator;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final GymCrmMapper mapper;
    private final GymCrmMetrics metrics;

    public CreatedProfile<Trainer> create(RegisterTrainerRequest request) {
        TrainingType specialization = findTrainingType(request.specializationId());
        String username = usernameGenerator.generate(request.firstName(), request.lastName());
        String rawPassword = passwordGenerator.generate();
        Credentials encoded = new Credentials(username, passwordEncoder.encode(rawPassword));

        Trainer created = trainerDao.save(mapper.toTrainer(request, specialization, encoded));
        String token = jwtService.generateToken(username, GymUserDetailsService.ROLE_TRAINER);
        metrics.recordTrainerRegistration();
        log.info("Created trainer profile with username '{}'", username);
        return new CreatedProfile<>(created, rawPassword, token);
    }

    @Transactional(readOnly = true)
    public TrainerProfile getProfile(String username) {
        Trainer trainer = findTrainer(username);
        log.debug("Selected trainer profile '{}'", username);
        return profileOf(trainer);
    }

    public TrainerProfile update(String username, UpdateTrainerRequest request) {
        Trainer trainer = findTrainer(username);
        trainer.getUser().setFirstName(request.firstName().trim());
        trainer.getUser().setLastName(request.lastName().trim());
        trainer.getUser().setActive(request.isActive());
        log.info("Updated trainer profile '{}'", username);
        return profileOf(trainerDao.update(trainer));
    }

    private Trainer findTrainer(String username) {
        return trainerDao.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Trainer", username));
    }

    private TrainerProfile profileOf(Trainer trainer) {
        return new TrainerProfile(trainer, traineeDao.findAllByTrainer(trainer.getUser().getUsername()));
    }

    private TrainingType findTrainingType(Long typeId) {
        return trainingTypeDao.findById(typeId).orElseThrow(() -> {
            log.warn("Unknown training type id {}", typeId);
            return new ResourceNotFoundException("Training type", String.valueOf(typeId));
        });
    }
}
