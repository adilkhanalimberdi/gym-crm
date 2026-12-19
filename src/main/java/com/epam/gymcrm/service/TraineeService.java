package com.epam.gymcrm.service;

import com.epam.gymcrm.dao.TraineeDao;
import com.epam.gymcrm.dao.TrainerDao;
import com.epam.gymcrm.dto.CreatedProfile;
import com.epam.gymcrm.dto.Credentials;
import com.epam.gymcrm.dto.PageQuery;
import com.epam.gymcrm.dto.request.RegisterTraineeRequest;
import com.epam.gymcrm.dto.request.UpdateTraineeRequest;
import com.epam.gymcrm.exception.ResourceNotFoundException;
import com.epam.gymcrm.mapper.GymCrmMapper;
import com.epam.gymcrm.metrics.GymCrmMetrics;
import com.epam.gymcrm.model.Trainee;
import com.epam.gymcrm.model.Trainer;
import com.epam.gymcrm.security.GymUserDetailsService;
import com.epam.gymcrm.security.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Trainee use cases. Authentication is enforced by Spring Security before protected endpoints reach
 * this service; {@link #create} stores the salted BCrypt hash and issues an initial Bearer JWT.
 */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class TraineeService {

    private final TraineeDao traineeDao;
    private final TrainerDao trainerDao;
    private final UsernameGenerator usernameGenerator;
    private final PasswordGenerator passwordGenerator;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final GymCrmMapper mapper;
    private final GymCrmMetrics metrics;

    public CreatedProfile<Trainee> create(RegisterTraineeRequest request) {
        String username = usernameGenerator.generate(request.firstName(), request.lastName());
        String rawPassword = passwordGenerator.generate();
        Credentials encoded = new Credentials(username, passwordEncoder.encode(rawPassword));

        Trainee created = traineeDao.save(mapper.toTrainee(request, encoded));
        String token = jwtService.generateToken(username, GymUserDetailsService.ROLE_TRAINEE);
        metrics.recordTraineeRegistration();
        log.info("Created trainee profile with username '{}'", username);
        return new CreatedProfile<>(created, rawPassword, token);
    }

    @Transactional(readOnly = true)
    public Trainee getProfile(String username) {
        Trainee trainee = findTrainee(username);
        log.debug("Selected trainee profile '{}'", username);
        return trainee;
    }

    public Trainee update(String username, UpdateTraineeRequest request) {
        Trainee trainee = findTrainee(username);
        trainee.getUser().setFirstName(request.firstName().trim());
        trainee.getUser().setLastName(request.lastName().trim());
        trainee.getUser().setActive(request.isActive());
        trainee.setDateOfBirth(request.dateOfBirth());
        trainee.setAddress(request.address());
        log.info("Updated trainee profile '{}'", username);
        return traineeDao.update(trainee);
    }

    /** Hard delete; the user record and all trainings of the trainee are removed with it. */
    public void delete(String username) {
        Trainee trainee = findTrainee(username);
        traineeDao.delete(trainee);
        log.info("Deleted trainee profile '{}' together with its trainings", username);
    }

    @Transactional(readOnly = true)
    public List<Trainer> getUnassignedTrainers(String username, PageQuery page) {
        findTrainee(username);
        List<Trainer> trainers = trainerDao.findNotAssignedToTrainee(username, page);
        log.debug("Found {} trainers not assigned to trainee '{}'", trainers.size(), username);
        return trainers;
    }

    /** Replaces the trainee's trainers with the trainers that have the given usernames. */
    public Trainee updateTrainers(String username, Collection<String> trainerUsernames) {
        Trainee trainee = findTrainee(username);
        Set<String> requested = new HashSet<>(trainerUsernames);
        List<Trainer> trainers = trainerDao.findAllByUsernames(requested);

        requested.removeAll(trainers.stream()
                .map(trainer -> trainer.getUser().getUsername())
                .toList());
        if (!requested.isEmpty()) {
            log.warn("Cannot update trainers of '{}': unknown trainers {}", username, requested);
            throw new ResourceNotFoundException("Trainer", String.join(", ", requested));
        }

        trainee.replaceTrainers(trainers);
        log.info("Trainee '{}' now has {} assigned trainer(s)", username, trainers.size());
        return traineeDao.update(trainee);
    }

    private Trainee findTrainee(String username) {
        return traineeDao.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Trainee", username));
    }
}
