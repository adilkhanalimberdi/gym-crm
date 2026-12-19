package com.epam.gymcrm.security;

import com.epam.gymcrm.dao.TraineeDao;
import com.epam.gymcrm.dao.TrainerDao;
import com.epam.gymcrm.dao.UserDao;
import com.epam.gymcrm.model.Trainee;
import com.epam.gymcrm.model.Trainer;
import com.epam.gymcrm.model.TrainingType;
import com.epam.gymcrm.model.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GymUserDetailsServiceTest {

    @Mock
    private UserDao userDao;
    @Mock
    private TraineeDao traineeDao;
    @Mock
    private TrainerDao trainerDao;
    @Mock
    private BruteForceProtectionService bruteForceProtectionService;
    @InjectMocks
    private GymUserDetailsService service;

    @Test
    void loadsTraineeWithRoleTrainee_andKeepsInactiveDomainUserEnabled() {
        User user = new User("John", "Smith", "John.Smith", "$2a$10$hash");
        user.setActive(false);
        when(userDao.findByUsername("John.Smith")).thenReturn(Optional.of(user));
        when(traineeDao.findByUsername("John.Smith")).thenReturn(Optional.of(new Trainee(user, null, null)));
        when(trainerDao.findByUsername("John.Smith")).thenReturn(Optional.empty());
        when(bruteForceProtectionService.isLocked("John.Smith")).thenReturn(false);

        UserDetails details = service.loadUserByUsername("John.Smith");

        assertEquals("John.Smith", details.getUsername());
        assertEquals("$2a$10$hash", details.getPassword());
        assertTrue(details.isEnabled());
        assertTrue(details.isAccountNonLocked());
        assertTrue(details.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals(GymUserDetailsService.ROLE_TRAINEE)));
    }

    @Test
    void loadsLockedTrainerWithRoleTrainer() {
        User user = new User("Anna", "Lee", "Anna.Lee", "$2a$10$hash");
        when(userDao.findByUsername("Anna.Lee")).thenReturn(Optional.of(user));
        when(traineeDao.findByUsername("Anna.Lee")).thenReturn(Optional.empty());
        when(trainerDao.findByUsername("Anna.Lee"))
                .thenReturn(Optional.of(new Trainer(user, new TrainingType(2L, "Yoga"))));
        when(bruteForceProtectionService.isLocked("Anna.Lee")).thenReturn(true);

        UserDetails details = service.loadUserByUsername("Anna.Lee");

        assertFalse(details.isAccountNonLocked());
        assertTrue(details.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals(GymUserDetailsService.ROLE_TRAINER)));
    }

    @Test
    void fallsBackToRoleUser_whenNeitherTraineeNorTrainer() {
        User user = new User("Admin", "User", "Admin.User", "$2a$10$hash");
        when(userDao.findByUsername("Admin.User")).thenReturn(Optional.of(user));
        when(traineeDao.findByUsername("Admin.User")).thenReturn(Optional.empty());
        when(trainerDao.findByUsername("Admin.User")).thenReturn(Optional.empty());
        when(bruteForceProtectionService.isLocked("Admin.User")).thenReturn(false);

        UserDetails details = service.loadUserByUsername("Admin.User");

        assertTrue(details.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals(GymUserDetailsService.ROLE_USER)));
    }

    @Test
    void throwsUsernameNotFound_whenUserMissing() {
        when(userDao.findByUsername("Ghost")).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername("Ghost"));
    }
}
