package com.epam.gymcrm.service;

import com.epam.gymcrm.dao.UserDao;
import com.epam.gymcrm.exception.AuthenticationFailedException;
import com.epam.gymcrm.exception.ConflictException;
import com.epam.gymcrm.exception.ResourceNotFoundException;
import com.epam.gymcrm.model.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Account operations shared by trainees and trainers: password change (with BCrypt) and activation. */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class UserService {

    private final UserDao userDao;
    private final PasswordEncoder passwordEncoder;

    public void changePassword(String username, String oldPassword, String newPassword) {
        User user = userDao.findByUsername(username)
                .orElseThrow(AuthenticationFailedException::new);
        if (oldPassword == null || !passwordEncoder.matches(oldPassword, user.getPassword())) {
            log.warn("Password change failed for user '{}': old password does not match", username);
            throw new AuthenticationFailedException();
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        userDao.update(user);
        log.info("Changed password of user '{}'", username);
    }

    /** Not idempotent: asking for the state the user is already in is a conflict. */
    public void changeActivation(String username, boolean active) {
        User user = userDao.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User", username));
        String state = active ? "active" : "inactive";
        if (user.isActive() == active) {
            log.warn("User '{}' is already {}", username, state);
            throw new ConflictException("User '" + username + "' is already " + state);
        }
        user.setActive(active);
        userDao.update(user);
        log.info("User '{}' is now {}", username, state);
    }
}
