package com.epam.gymcrm.service;

import com.epam.gymcrm.dao.TraineeDao;
import com.epam.gymcrm.dao.TrainerDao;
import com.epam.gymcrm.dao.TrainingDao;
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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/** Training use cases; callers are authenticated by Spring Security before reaching this service. */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class TrainingService {

    private final TrainingDao trainingDao;
    private final TraineeDao traineeDao;
    private final TrainerDao trainerDao;
    private final GymCrmMetrics metrics;

    /** The caller has to be the trainee or the trainer of the new training. */
    public Training addTraining(String callerUsername, AddTrainingRequest request) {
        Trainee trainee = traineeDao.findByUsername(request.traineeUsername())
                .orElseThrow(() -> new ResourceNotFoundException("Trainee", request.traineeUsername()));
        Trainer trainer = trainerDao.findByUsername(request.trainerUsername())
                .orElseThrow(() -> new ResourceNotFoundException("Trainer", request.trainerUsername()));
        checkParticipant(callerUsername, trainee, trainer);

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
            String username,
            TraineeTrainingCriteria criteria,
            PageQuery page
    ) {
        traineeDao.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Trainee", username));
        checkDateRange(criteria.fromDate(), criteria.toDate());
        List<Training> trainings = trainingDao.findByTrainee(username, criteria, page);
        log.debug("Found {} trainings of trainee '{}'", trainings.size(), username);
        return trainings;
    }

    @Transactional(readOnly = true)
    public List<Training> getTrainerTrainings(
            String username,
            TrainerTrainingCriteria criteria,
            PageQuery page
    ) {
        trainerDao.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Trainer", username));
        checkDateRange(criteria.fromDate(), criteria.toDate());
        List<Training> trainings = trainingDao.findByTrainer(username, criteria, page);
        log.debug("Found {} trainings of trainer '{}'", trainings.size(), username);
        return trainings;
    }

    private void checkParticipant(String caller, Trainee trainee, Trainer trainer) {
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
