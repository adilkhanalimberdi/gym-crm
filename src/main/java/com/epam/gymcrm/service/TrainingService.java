package com.epam.gymcrm.service;

import com.epam.gymcrm.dao.TraineeDao;
import com.epam.gymcrm.dao.TrainerDao;
import com.epam.gymcrm.dao.TrainingDao;
import com.epam.gymcrm.dto.Credentials;
import com.epam.gymcrm.dto.PageQuery;
import com.epam.gymcrm.dto.TraineeTrainingCriteria;
import com.epam.gymcrm.dto.TrainerTrainingCriteria;
import com.epam.gymcrm.dto.request.AddTrainingRequest;
import com.epam.gymcrm.exception.InvalidRequestException;
import com.epam.gymcrm.exception.OperationNotAllowedException;
import com.epam.gymcrm.exception.ResourceNotFoundException;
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

import java.time.LocalDate;
import java.util.List;

/** Training use cases; every method first authenticates the caller and runs in one transaction. */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class TrainingService {

    private final TrainingDao trainingDao;
    private final TraineeDao traineeDao;
    private final TrainerDao trainerDao;
    private final AuthenticationService authenticationService;
    private final GymCrmMetrics metrics;
    private final TrainerWorkloadNotifier workloadNotifier;

    /** The caller has to be the trainee or the trainer of the new training. */
    public Training addTraining(Credentials credentials, AddTrainingRequest request) {
        authenticationService.authenticate(credentials);
        Trainee trainee = traineeDao.findByUsername(request.traineeUsername())
                .orElseThrow(() -> new ResourceNotFoundException("Trainee", request.traineeUsername()));
        Trainer trainer = trainerDao.findByUsername(request.trainerUsername())
                .orElseThrow(() -> new ResourceNotFoundException("Trainer", request.trainerUsername()));
        checkParticipant(
                credentials,
                trainee,
                trainer
        );

        Training training = new Training(
                trainee.toParticipant(),
                trainer.toParticipant(),
                request.trainingName(),
                trainer.getSpecialization(),
                request.trainingDate(),
                request.duration()
        );
        Training created = trainingDao.save(training);
        metrics.recordTrainingCreated(trainer.getSpecialization().getName());
        workloadNotifier.notifyWorkload(TrainerWorkloadRequest.forAdd(trainer, created));
        log.info(
                "Added training '{}' for trainee '{}' with trainer '{}'",
                request.trainingName(),
                request.traineeUsername(),
                request.trainerUsername()
        );
        return created;
    }

    @Transactional(readOnly = true)
    public List<Training> getTraineeTrainings(
            Credentials credentials,
            TraineeTrainingCriteria criteria,
            PageQuery page
    ) {
        authenticationService.authenticateTrainee(credentials);
        checkDateRange(criteria.fromDate(), criteria.toDate());
        List<Training> trainings = trainingDao.findByTrainee(
                credentials.username(),
                criteria,
                page
        );
        log.debug(
                "Found {} trainings of trainee '{}'",
                trainings.size(),
                credentials.username()
        );
        return trainings;
    }

    @Transactional(readOnly = true)
    public List<Training> getTrainerTrainings(
            Credentials credentials,
            TrainerTrainingCriteria criteria,
            PageQuery page
    ) {
        authenticationService.authenticateTrainer(credentials);
        checkDateRange(criteria.fromDate(), criteria.toDate());
        List<Training> trainings = trainingDao.findByTrainer(
                credentials.username(),
                criteria,
                page
        );
        log.debug(
                "Found {} trainings of trainer '{}'",
                trainings.size(),
                credentials.username()
        );
        return trainings;
    }

    private void checkParticipant(
            Credentials credentials,
            Trainee trainee,
            Trainer trainer
    ) {
        String caller = credentials.username();
        boolean isTrainee = caller.equals(trainee.getUser().getUsername());
        boolean isTrainer = caller.equals(trainer.getUser().getUsername());
        if (!isTrainee && !isTrainer) {
            log.warn("User '{}' tried to add a training they do not take part in", caller);
            throw new OperationNotAllowedException("Only the trainee or the trainer can add this training");
        }
    }

    /** A rule across two filters, which bean validation on single fields cannot express. */
    private void checkDateRange(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new InvalidRequestException("From date must not be after to date");
        }
    }
}
