package com.epam.gymcrm.service;

import com.epam.gymcrm.dao.UserDao;
import com.epam.gymcrm.exception.AuthenticationFailedException;
import com.epam.gymcrm.exception.ConflictException;
import com.epam.gymcrm.exception.ResourceNotFoundException;
import com.epam.gymcrm.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    private static final String USERNAME = "John.Smith";

    @Mock
    private UserDao userDao;
    @Spy
    private PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    @InjectMocks
    private UserService service;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User("John", "Smith", USERNAME, passwordEncoder.encode("secret"));
    }

    @Test
    void changePassword_storesNewSaltedBcryptHash() {
        when(userDao.findByUsername(USERNAME)).thenReturn(Optional.of(user));

        service.changePassword(USERNAME, "secret", "newSecret");

        assertNotEquals("newSecret", user.getPassword());
        assertTrue(passwordEncoder.matches("newSecret", user.getPassword()));
        verify(userDao).update(user);
    }

    @Test
    void changePassword_failsWhenOldPasswordDoesNotMatch() {
        when(userDao.findByUsername(USERNAME)).thenReturn(Optional.of(user));

        assertThrows(AuthenticationFailedException.class, () -> service.changePassword(USERNAME, "wrong", "newSecret"));
        verify(userDao, never()).update(user);
    }

    @Test
    void changePassword_failsWhenUserMissing() {
        when(userDao.findByUsername(USERNAME)).thenReturn(Optional.empty());

        assertThrows(AuthenticationFailedException.class, () -> service.changePassword(USERNAME, "secret", "newSecret"));
    }

    @Test
    void changeActivation_deactivatesActiveUser() {
        when(userDao.findByUsername(USERNAME)).thenReturn(Optional.of(user));

        service.changeActivation(USERNAME, false);

        assertFalse(user.isActive());
        verify(userDao).update(user);
    }

    @Test
    void changeActivation_activatesInactiveUser() {
        user.setActive(false);
        when(userDao.findByUsername(USERNAME)).thenReturn(Optional.of(user));

        service.changeActivation(USERNAME, true);

        assertTrue(user.isActive());
        verify(userDao).update(user);
    }

    @Test
    void changeActivation_isNotIdempotent_repeatingTheSameStateIsAConflict() {
        when(userDao.findByUsername(USERNAME)).thenReturn(Optional.of(user));

        assertThrows(ConflictException.class, () -> service.changeActivation(USERNAME, true));
        assertTrue(user.isActive());
        verify(userDao, never()).update(user);
    }

    @Test
    void changeActivation_throwsNotFoundWhenUserMissing() {
        when(userDao.findByUsername(USERNAME)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.changeActivation(USERNAME, false));
    }
}
