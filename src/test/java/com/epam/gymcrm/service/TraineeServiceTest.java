package com.epam.gymcrm.service;

import com.epam.gymcrm.dao.TraineeDao;
import com.epam.gymcrm.dao.TrainerDao;
import com.epam.gymcrm.dto.CreatedProfile;
import com.epam.gymcrm.dto.PageQuery;
import com.epam.gymcrm.dto.request.RegisterTraineeRequest;
import com.epam.gymcrm.dto.request.UpdateTraineeRequest;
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

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TraineeServiceTest {

    private static final String USERNAME = "John.Smith";

    @Mock
    private TraineeDao traineeDao;
    @Mock
    private TrainerDao trainerDao;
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
    @InjectMocks
    private TraineeService service;

    private Trainee trainee;

    @BeforeEach
    void setUp() {
        trainee = new Trainee(
                new User("John", "Smith", USERNAME, "$2a$10$hash"),
                LocalDate.of(1990, 1, 1),
                "Street 1"
        );
    }

    private Trainer trainerWithUsername(String username) {
        return new Trainer(new User("T", "T", username, "$2a$10$hash"), new TrainingType(1L, "Yoga"));
    }

    @Test
    void create_generatesUsernameAndSaltedBcryptPassword_andIssuesJwt() {
        when(usernameGenerator.generate("John", "Smith")).thenReturn("John.Smith1");
        when(passwordGenerator.generate()).thenReturn("abcde12345");
        when(traineeDao.save(any(Trainee.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jwtService.generateToken("John.Smith1", GymUserDetailsService.ROLE_TRAINEE)).thenReturn("jwt-token");

        CreatedProfile<Trainee> result = service.create(new RegisterTraineeRequest(
                "John",
                "Smith",
                LocalDate.of(1990, 1, 1),
                "Street 1"
        ));

        Trainee created = result.profile();
        assertEquals("John.Smith1", created.getUser().getUsername());
        assertEquals("abcde12345", result.rawPassword());
        assertEquals("jwt-token", result.token());
        assertNotEquals("abcde12345", created.getUser().getPassword());
        assertTrue(passwordEncoder.matches("abcde12345", created.getUser().getPassword()));
        assertEquals("John", created.getUser().getFirstName());
        assertTrue(created.getUser().isActive());
        verify(metrics).recordTraineeRegistration();
        assertEquals("Street 1", created.getAddress());
    }

    @Test
    void getProfile_returnsTrainee() {
        when(traineeDao.findByUsername(USERNAME)).thenReturn(Optional.of(trainee));

        assertEquals(trainee, service.getProfile(USERNAME));
    }

    @Test
    void getProfile_throwsNotFoundWhenMissing() {
        when(traineeDao.findByUsername(USERNAME)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.getProfile(USERNAME));
    }

    @Test
    void update_changesProfileFieldsAndKeepsUsername() {
        when(traineeDao.findByUsername(USERNAME)).thenReturn(Optional.of(trainee));
        when(traineeDao.update(trainee)).thenReturn(trainee);

        Trainee updated = service.update(USERNAME,
                new UpdateTraineeRequest(
                        "Johnny",
                        "Smythe",
                        LocalDate.of(1985, 2, 3),
                        "New Street",
                        false
                ));

        assertFalse(updated.getUser().isActive());
        assertEquals("Johnny", updated.getUser().getFirstName());
        assertEquals("Smythe", updated.getUser().getLastName());
        assertEquals(LocalDate.of(1985, 2, 3), updated.getDateOfBirth());
        assertEquals("New Street", updated.getAddress());
        assertEquals(USERNAME, updated.getUser().getUsername());
    }

    @Test
    void delete_removesTrainee() {
        when(traineeDao.findByUsername(USERNAME)).thenReturn(Optional.of(trainee));

        service.delete(USERNAME);

        verify(traineeDao).delete(trainee);
    }

    @Test
    void getUnassignedTrainers_returnsTrainersFromDao() {
        List<Trainer> trainers = List.of(trainerWithUsername("Anna.Lee"));
        when(traineeDao.findByUsername(USERNAME)).thenReturn(Optional.of(trainee));
        when(trainerDao.findNotAssignedToTrainee(USERNAME, PageQuery.firstPage())).thenReturn(trainers);

        assertEquals(trainers, service.getUnassignedTrainers(USERNAME, PageQuery.firstPage()));
    }

    @Test
    void updateTrainers_replacesAssignedTrainers() {
        Trainer anna = trainerWithUsername("Anna.Lee");
        Trainer mark = trainerWithUsername("Mark.Taylor");
        trainee.replaceTrainers(List.of(mark));
        when(traineeDao.findByUsername(USERNAME)).thenReturn(Optional.of(trainee));
        when(trainerDao.findAllByUsernames(any())).thenReturn(List.of(anna));
        when(traineeDao.update(trainee)).thenReturn(trainee);

        Trainee updated = service.updateTrainers(USERNAME, List.of("Anna.Lee"));

        assertEquals(1, updated.getTrainers().size());
        assertTrue(updated.getTrainers().contains(anna));
    }

    @Test
    void updateTrainers_failsForUnknownTrainer_andKeepsCurrentTrainers() {
        Trainer mark = trainerWithUsername("Mark.Taylor");
        trainee.replaceTrainers(List.of(mark));
        when(traineeDao.findByUsername(USERNAME)).thenReturn(Optional.of(trainee));
        when(trainerDao.findAllByUsernames(any())).thenReturn(List.of());

        assertThrows(ResourceNotFoundException.class, () -> service.updateTrainers(USERNAME, List.of("Ghost.Trainer")));
        assertTrue(trainee.getTrainers().contains(mark));
        verify(traineeDao, never()).update(any());
    }
}
