package com.epam.gymcrm.service;

import com.epam.gymcrm.dao.TraineeDao;
import com.epam.gymcrm.dao.TrainerDao;
import com.epam.gymcrm.dao.TrainingDao;
import com.epam.gymcrm.dto.Credentials;
import com.epam.gymcrm.dto.PageQuery;
import com.epam.gymcrm.dto.request.RegisterTraineeRequest;
import com.epam.gymcrm.dto.request.UpdateTraineeRequest;
import com.epam.gymcrm.exception.ResourceNotFoundException;
import com.epam.gymcrm.mapper.GymCrmMapper;
import com.epam.gymcrm.metrics.GymCrmMetrics;
import com.epam.gymcrm.model.Trainee;
import com.epam.gymcrm.model.Trainer;
import com.epam.gymcrm.model.Training;
import com.epam.gymcrm.workload.TrainerWorkloadNotifier;
import com.epam.gymcrm.workload.TrainerWorkloadRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Trainee use cases. Except for {@link #create}, every method first authenticates the caller and then
 * works on that caller's own profile. Each public method runs in one transaction. Requests are validated
 * at the REST boundary, so the service does not repeat that.
 */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class TraineeService {

    private final TraineeDao traineeDao;
    private final TrainerDao trainerDao;
    private final TrainingDao trainingDao;
    private final AuthenticationService authenticationService;
    private final UsernameGenerator usernameGenerator;
    private final PasswordGenerator passwordGenerator;
    private final GymCrmMapper mapper;
    private final GymCrmMetrics metrics;
    private final TrainerWorkloadNotifier workloadNotifier;

    public Trainee create(RegisterTraineeRequest request) {
        Credentials generated = new Credentials(
                usernameGenerator.generate(request.firstName(), request.lastName()),
                passwordGenerator.generate()
        );
        Trainee created = traineeDao.save(mapper.toTrainee(request, generated));
        metrics.recordTraineeRegistration();
        log.info("Created trainee profile with username '{}'", generated.username());
        return created;
    }

    @Transactional(readOnly = true)
    public Trainee getProfile(Credentials credentials) {
        Trainee trainee = authenticationService.authenticateTrainee(credentials);
        log.debug("Selected trainee profile '{}'", credentials.username());
        return trainee;
    }

    public Trainee update(Credentials credentials, UpdateTraineeRequest request) {
        Trainee trainee = authenticationService.authenticateTrainee(credentials);
        trainee.getUser().setFirstName(request.firstName().trim());
        trainee.getUser().setLastName(request.lastName().trim());
        trainee.getUser().setActive(request.isActive());
        trainee.setDateOfBirth(request.dateOfBirth());
        trainee.setAddress(request.address());
        log.info("Updated trainee profile '{}'", credentials.username());
        return traineeDao.update(trainee);
    }

    /** Hard delete; the user record and all trainings of the trainee are removed with it. */
    public void delete(Credentials credentials) {
        Trainee trainee = authenticationService.authenticateTrainee(credentials);
        List<Training> deletedTrainings = trainingDao.findAllByTraineeUsername(trainee.getUser().getUsername());
        traineeDao.delete(trainee);
        notifyDeletedTrainings(deletedTrainings);
        log.info(
                "Deleted trainee profile '{}' together with {} training(s)",
                credentials.username(),
                deletedTrainings.size()
        );
    }

    private void notifyDeletedTrainings(List<Training> deletedTrainings) {
        if (deletedTrainings == null || deletedTrainings.isEmpty()) {
            return;
        }
        Set<String> trainerUsernames = deletedTrainings.stream()
                .map(training -> training.getTrainer().username())
                .collect(Collectors.toSet());
        Map<String, Boolean> activeByUsername = trainerDao.findAllByUsernames(trainerUsernames).stream()
                .collect(Collectors.toMap(
                        trainer -> trainer.getUser().getUsername(),
                        trainer -> trainer.getUser().isActive()
                ));
        for (Training training : deletedTrainings) {
            boolean trainerActive = activeByUsername.getOrDefault(training.getTrainer().username(), true);
            workloadNotifier.notifyWorkload(TrainerWorkloadRequest.forDelete(training, trainerActive));
        }
    }

    @Transactional(readOnly = true)
    public List<Trainer> getUnassignedTrainers(Credentials credentials, PageQuery page) {
        authenticationService.authenticateTrainee(credentials);
        List<Trainer> trainers = trainerDao.findNotAssignedToTrainee(credentials.username(), page);
        log.debug(
                "Found {} trainers not assigned to trainee '{}'",
                trainers.size(),
                credentials.username()
        );
        return trainers;
    }

    /** Replaces the trainee's trainers with the trainers that have the given usernames. */
    public Trainee updateTrainers(Credentials credentials, Collection<String> trainerUsernames) {
        Trainee trainee = authenticationService.authenticateTrainee(credentials);
        Set<String> requested = new HashSet<>(trainerUsernames);
        List<Trainer> trainers = trainerDao.findAllByUsernames(requested);

        requested.removeAll(trainers.stream()
                .map(trainer -> trainer.getUser().getUsername())
                .toList());
        if (!requested.isEmpty()) {
            log.warn(
                    "Cannot update trainers of '{}': unknown trainers {}",
                    credentials.username(),
                    requested
            );
            throw new ResourceNotFoundException("Trainer", String.join(", ", requested));
        }

        trainee.replaceTrainers(trainers);
        log.info(
                "Trainee '{}' now has {} assigned trainer(s)",
                credentials.username(),
                trainers.size()
        );
        return traineeDao.update(trainee);
    }
}
