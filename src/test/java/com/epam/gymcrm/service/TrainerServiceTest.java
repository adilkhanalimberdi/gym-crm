package com.epam.gymcrm.service;

import com.epam.gymcrm.dao.TraineeDao;
import com.epam.gymcrm.dao.TrainerDao;
import com.epam.gymcrm.dao.TrainingTypeDao;
import com.epam.gymcrm.dto.CreatedProfile;
import com.epam.gymcrm.dto.TrainerProfile;
import com.epam.gymcrm.dto.request.RegisterTrainerRequest;
import com.epam.gymcrm.dto.request.UpdateTrainerRequest;
import com.epam.gymcrm.exception.ResourceNotFoundException;
import com.epam.gymcrm.mapper.GymCrmMapper;
import com.epam.gymcrm.metrics.GymCrmMetrics;
import com.epam.gymcrm.model.Trainee;
import com.epam.gymcrm.model.Trainer;
import com.epam.gymcrm.model.TrainingType;
import com.epam.gymcrm.model.User;
import com.epam.gymcrm.security.GymUserDetailsService;
import com.epam.gymcrm.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TrainerServiceTest {

    private static final String USERNAME = "Anna.Lee";

    @Mock
    private TrainerDao trainerDao;
    @Mock
    private TraineeDao traineeDao;
    @Mock
    private TrainingTypeDao trainingTypeDao;
    @Mock
    private UsernameGenerator usernameGenerator;
    @Mock
    private PasswordGenerator passwordGenerator;
    @Spy
    private PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    @Mock
    private JwtService jwtService;
    @Spy
    private GymCrmMapper mapper = new GymCrmMapper();
    @Mock
    private GymCrmMetrics metrics;
    private final TrainingType yoga = new TrainingType(2L, "Yoga");
    @InjectMocks
    private TrainerService service;

    private Trainer trainer;

    @BeforeEach
    void setUp() {
        trainer = new Trainer(new User("Anna", "Lee", USERNAME, "$2a$10$hash"), yoga);
    }

    @Test
    void create_generatesUsernameAndSaltedBcryptPassword_andIssuesJwt() {
        when(trainingTypeDao.findById(2L)).thenReturn(Optional.of(yoga));
        when(usernameGenerator.generate("Anna", "Lee")).thenReturn(USERNAME);
        when(passwordGenerator.generate()).thenReturn("abcde12345");
        when(trainerDao.save(any(Trainer.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jwtService.generateToken(USERNAME, GymUserDetailsService.ROLE_TRAINER)).thenReturn("jwt-token");

        CreatedProfile<Trainer> result = service.create(new RegisterTrainerRequest("Anna", "Lee", 2L));

        Trainer created = result.profile();
        assertEquals(USERNAME, created.getUser().getUsername());
        assertEquals("abcde12345", result.rawPassword());
        assertEquals("jwt-token", result.token());
        assertNotEquals("abcde12345", created.getUser().getPassword());
        assertTrue(passwordEncoder.matches("abcde12345", created.getUser().getPassword()));
        assertTrue(created.getUser().isActive());
        verify(metrics).recordTrainerRegistration();
        assertSame(yoga, created.getSpecialization());
    }

    @Test
    void create_rejectsUnknownSpecialization() {
        when(trainingTypeDao.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.create(new RegisterTrainerRequest("Anna", "Lee", 99L)));
        verifyNoInteractions(trainerDao);
    }

    @Test
    void getProfile_returnsTrainerWithItsTrainees() {
        Trainee trainee = new Trainee(new User("John", "Smith", "John.Smith", "$2a$10$hash"), null, null);
        when(trainerDao.findByUsername(USERNAME)).thenReturn(Optional.of(trainer));
        when(traineeDao.findAllByTrainer(USERNAME)).thenReturn(List.of(trainee));

        TrainerProfile profile = service.getProfile(USERNAME);

        assertSame(trainer, profile.trainer());
        assertEquals(List.of(trainee), profile.trainees());
    }

    @Test
    void getProfile_throwsNotFoundWhenMissing() {
        when(trainerDao.findByUsername(USERNAME)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.getProfile(USERNAME));
    }

    @Test
    void update_changesNameAndActiveFlagAndKeepsSpecialization() {
        when(trainerDao.findByUsername(USERNAME)).thenReturn(Optional.of(trainer));
        when(trainerDao.update(trainer)).thenReturn(trainer);
        when(traineeDao.findAllByTrainer(USERNAME)).thenReturn(List.of());

        TrainerProfile updated = service.update(USERNAME, new UpdateTrainerRequest("Annie", "Leigh", false));

        assertEquals("Annie", updated.trainer().getUser().getFirstName());
        assertEquals("Leigh", updated.trainer().getUser().getLastName());
        assertFalse(updated.trainer().getUser().isActive());
        assertSame(yoga, updated.trainer().getSpecialization());
    }
}
