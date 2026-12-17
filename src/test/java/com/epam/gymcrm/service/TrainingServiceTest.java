package com.epam.gymcrm.service;

import com.epam.gymcrm.dao.TraineeDao;
import com.epam.gymcrm.dao.TrainerDao;
import com.epam.gymcrm.dao.TrainingDao;
import com.epam.gymcrm.dto.Credentials;
import com.epam.gymcrm.dto.PageQuery;
import com.epam.gymcrm.dto.TraineeTrainingCriteria;
import com.epam.gymcrm.dto.TrainerTrainingCriteria;
import com.epam.gymcrm.dto.request.AddTrainingRequest;
import com.epam.gymcrm.exception.AuthenticationFailedException;
import com.epam.gymcrm.exception.InvalidRequestException;
import com.epam.gymcrm.exception.OperationNotAllowedException;
import com.epam.gymcrm.exception.ResourceNotFoundException;
import com.epam.gymcrm.metrics.GymCrmMetrics;
import com.epam.gymcrm.model.Trainee;
import com.epam.gymcrm.model.Trainer;
import com.epam.gymcrm.model.Training;
import com.epam.gymcrm.model.TrainingType;
import com.epam.gymcrm.model.User;
import com.epam.gymcrm.workload.TrainerWorkloadNotifier;
import com.epam.gymcrm.workload.TrainerWorkloadRequest;
import com.epam.gymcrm.workload.WorkloadActionType;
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
    private static final Credentials TRAINEE_CREDENTIALS = new Credentials("John.Smith", "pw1");
    private static final Credentials TRAINER_CREDENTIALS = new Credentials("Anna.Lee", "pw2");
    private static final AddTrainingRequest REQUEST = new AddTrainingRequest(
            "John.Smith",
            "Anna.Lee",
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
    private AuthenticationService authenticationService;
    @Mock
    private GymCrmMetrics metrics;
    @Mock
    private TrainerWorkloadNotifier workloadNotifier;
    private final TrainingType yoga = new TrainingType(1L, "Yoga");
    @InjectMocks
    private TrainingService service;

    private Trainee trainee;
    private Trainer trainer;

    @BeforeEach
    void setUp() {
        trainee = new Trainee(new User("John", "Smith", "John.Smith", "pw1"), null, null);
        trainer = new Trainer(new User("Anna", "Lee", "Anna.Lee", "pw2"), yoga);
    }

    private void stubExistingParticipants() {
        when(traineeDao.findByUsername("John.Smith")).thenReturn(Optional.of(trainee));
        when(trainerDao.findByUsername("Anna.Lee")).thenReturn(Optional.of(trainer));
    }

    @Test
    void addTraining_savesTrainingOfTrainerSpecialization_whenCalledByTrainee() {
        stubExistingParticipants();
        when(trainingDao.save(any(Training.class))).thenAnswer(inv -> inv.getArgument(0));

        Training created = service.addTraining(TRAINEE_CREDENTIALS, REQUEST);

        assertEquals(trainee.toParticipant(), created.getTrainee());
        assertEquals(trainer.toParticipant(), created.getTrainer());
        assertSame(yoga, created.getTrainingType());
        assertEquals("Morning Yoga", created.getTrainingName());
        assertEquals(DATE, created.getTrainingDate());
        assertEquals(60, created.getDuration());
        verify(metrics).recordTrainingCreated("Yoga");
        verify(workloadNotifier).notifyWorkload(new TrainerWorkloadRequest(
                "Anna.Lee", "Anna", "Lee", true, DATE, 60, WorkloadActionType.ADD
        ));
    }

    @Test
    void addTraining_savesTraining_whenCalledByTrainer() {
        stubExistingParticipants();
        when(trainingDao.save(any(Training.class))).thenAnswer(inv -> inv.getArgument(0));

        Training created = service.addTraining(TRAINER_CREDENTIALS, REQUEST);

        assertEquals("Morning Yoga", created.getTrainingName());
    }

    @Test
    void addTraining_isDenied_whenCallerTakesNoPartInTheTraining() {
        stubExistingParticipants();

        assertThrows(OperationNotAllowedException.class,
                () -> service.addTraining(new Credentials("Eve.Stranger", "pw"), REQUEST));
        verify(trainingDao, never()).save(any());
    }

    @Test
    void addTraining_failsWhenAuthenticationFails() {
        when(authenticationService.authenticate(TRAINEE_CREDENTIALS)).thenThrow(new AuthenticationFailedException());

        assertThrows(AuthenticationFailedException.class, () -> service.addTraining(TRAINEE_CREDENTIALS, REQUEST));
        verifyNoInteractions(trainingDao, traineeDao);
    }

    @Test
    void addTraining_failsForUnknownTrainee() {
        when(traineeDao.findByUsername("John.Smith")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.addTraining(TRAINEE_CREDENTIALS, REQUEST));
    }

    @Test
    void addTraining_failsForUnknownTrainer() {
        when(traineeDao.findByUsername("John.Smith")).thenReturn(Optional.of(trainee));
        when(trainerDao.findByUsername("Anna.Lee")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.addTraining(TRAINEE_CREDENTIALS, REQUEST));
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
        when(trainingDao.findByTrainee("John.Smith", criteria, PageQuery.firstPage())).thenReturn(trainings);

        assertEquals(trainings, service.getTraineeTrainings(TRAINEE_CREDENTIALS, criteria, PageQuery.firstPage()));
        verify(authenticationService).authenticateTrainee(TRAINEE_CREDENTIALS);
    }

    @Test
    void getTraineeTrainings_rejectsInvertedDateRange() {
        var criteria = new TraineeTrainingCriteria(DATE.plusDays(1), DATE, null, null);

        assertThrows(InvalidRequestException.class,
                () -> service.getTraineeTrainings(TRAINEE_CREDENTIALS, criteria, PageQuery.firstPage()));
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
        when(trainingDao.findByTrainer("Anna.Lee", criteria, PageQuery.firstPage())).thenReturn(trainings);

        assertEquals(trainings, service.getTrainerTrainings(TRAINER_CREDENTIALS, criteria, PageQuery.firstPage()));
        verify(authenticationService).authenticateTrainer(TRAINER_CREDENTIALS);
    }

    @Test
    void getTrainerTrainings_rejectsInvertedDateRange() {
        var criteria = new TrainerTrainingCriteria(DATE.plusDays(1), DATE, null);

        assertThrows(InvalidRequestException.class,
                () -> service.getTrainerTrainings(TRAINER_CREDENTIALS, criteria, PageQuery.firstPage()));
        verifyNoInteractions(trainingDao);
    }
}
