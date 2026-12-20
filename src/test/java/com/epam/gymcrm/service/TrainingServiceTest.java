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
import com.epam.gymcrm.model.TrainingType;
import com.epam.gymcrm.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TrainingServiceTest {

    private static final LocalDate DATE = LocalDate.of(2025, 3, 1);
    private static final String TRAINEE_USERNAME = "John.Smith";
    private static final String TRAINER_USERNAME = "Anna.Lee";
    private static final AddTrainingRequest REQUEST = new AddTrainingRequest(
            TRAINEE_USERNAME,
            TRAINER_USERNAME,
            "Morning Yoga",
            DATE,
            60
    );

    @Mock
    private TrainingDao trainingDao;
    @Mock
    private TraineeDao traineeDao;
    @Mock
    private TrainerDao trainerDao;
    @Mock
    private GymCrmMetrics metrics;
    private final TrainingType yoga = new TrainingType(1L, "Yoga");
    @InjectMocks
    private TrainingService service;

    private Trainee trainee;
    private Trainer trainer;

    @BeforeEach
    void setUp() {
        trainee = new Trainee(new User("John", "Smith", TRAINEE_USERNAME, "$2a$10$hash"), null, null);
        trainer = new Trainer(new User("Anna", "Lee", TRAINER_USERNAME, "$2a$10$hash"), yoga);
    }

    private void stubExistingParticipants() {
        when(traineeDao.findByUsername(TRAINEE_USERNAME)).thenReturn(Optional.of(trainee));
        when(trainerDao.findByUsername(TRAINER_USERNAME)).thenReturn(Optional.of(trainer));
    }

    @Test
    void addTraining_savesTrainingOfTrainerSpecialization_whenCalledByTrainee() {
        stubExistingParticipants();
        when(trainingDao.save(any(Training.class))).thenAnswer(inv -> inv.getArgument(0));

        Training created = service.addTraining(TRAINEE_USERNAME, REQUEST);

        assertEquals(trainee.toParticipant(), created.getTrainee());
        assertEquals(trainer.toParticipant(), created.getTrainer());
        assertSame(yoga, created.getTrainingType());
        assertEquals("Morning Yoga", created.getTrainingName());
        assertEquals(DATE, created.getTrainingDate());
        assertEquals(60, created.getDuration());
        verify(metrics).recordTrainingCreated("Yoga");
    }

    @Test
    void addTraining_savesTraining_whenCalledByTrainer() {
        stubExistingParticipants();
        when(trainingDao.save(any(Training.class))).thenAnswer(inv -> inv.getArgument(0));

        Training created = service.addTraining(TRAINER_USERNAME, REQUEST);

        assertEquals("Morning Yoga", created.getTrainingName());
    }

    @Test
    void addTraining_isDenied_whenCallerTakesNoPartInTheTraining() {
        stubExistingParticipants();

        assertThrows(OperationNotAllowedException.class, () -> service.addTraining("Eve.Stranger", REQUEST));
        verify(trainingDao, never()).save(any());
    }

    @Test
    void addTraining_failsForUnknownTrainee() {
        when(traineeDao.findByUsername(TRAINEE_USERNAME)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.addTraining(TRAINEE_USERNAME, REQUEST));
    }

    @Test
    void addTraining_failsForUnknownTrainer() {
        when(traineeDao.findByUsername(TRAINEE_USERNAME)).thenReturn(Optional.of(trainee));
        when(trainerDao.findByUsername(TRAINER_USERNAME)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.addTraining(TRAINEE_USERNAME, REQUEST));
    }

    @Test
    void getTraineeTrainings_returnsTrainingsFromDao() {
        var criteria = new TraineeTrainingCriteria(DATE, DATE.plusDays(5), "Anna", "Yoga");
        List<Training> trainings = List.of(new Training(
                trainee.toParticipant(),
                trainer.toParticipant(),
                "Yoga",
                yoga,
                DATE,
                60
        ));
        when(traineeDao.findByUsername(TRAINEE_USERNAME)).thenReturn(Optional.of(trainee));
        when(trainingDao.findByTrainee(TRAINEE_USERNAME, criteria, PageQuery.firstPage())).thenReturn(trainings);

        assertEquals(trainings, service.getTraineeTrainings(TRAINEE_USERNAME, criteria, PageQuery.firstPage()));
    }

    @Test
    void getTraineeTrainings_rejectsInvertedDateRange() {
        var criteria = new TraineeTrainingCriteria(DATE.plusDays(1), DATE, null, null);
        when(traineeDao.findByUsername(TRAINEE_USERNAME)).thenReturn(Optional.of(trainee));

        assertThrows(InvalidRequestException.class,
                () -> service.getTraineeTrainings(TRAINEE_USERNAME, criteria, PageQuery.firstPage()));
        verifyNoInteractions(trainingDao);
    }

    @Test
    void getTrainerTrainings_returnsTrainingsFromDao() {
        var criteria = new TrainerTrainingCriteria(null, null, "John");
        List<Training> trainings = List.of(new Training(
                trainee.toParticipant(),
                trainer.toParticipant(),
                "Yoga",
                yoga,
                DATE,
                60
        ));
        when(trainerDao.findByUsername(TRAINER_USERNAME)).thenReturn(Optional.of(trainer));
        when(trainingDao.findByTrainer(TRAINER_USERNAME, criteria, PageQuery.firstPage())).thenReturn(trainings);

        assertEquals(trainings, service.getTrainerTrainings(TRAINER_USERNAME, criteria, PageQuery.firstPage()));
    }

    @Test
    void getTrainerTrainings_rejectsInvertedDateRange() {
        var criteria = new TrainerTrainingCriteria(DATE.plusDays(1), DATE, null);
        when(trainerDao.findByUsername(TRAINER_USERNAME)).thenReturn(Optional.of(trainer));

        assertThrows(InvalidRequestException.class,
                () -> service.getTrainerTrainings(TRAINER_USERNAME, criteria, PageQuery.firstPage()));
        verifyNoInteractions(trainingDao);
    }
}
