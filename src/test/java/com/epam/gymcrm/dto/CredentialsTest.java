package com.epam.gymcrm.dto;

import com.epam.gymcrm.dto.request.LoginRequest;
import com.epam.gymcrm.dto.response.LoginResponse;
import com.epam.gymcrm.dto.response.RegistrationResponse;
import com.epam.gymcrm.model.Trainee;
import com.epam.gymcrm.model.User;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Passwords and tokens must never show up when objects are logged. */
class CredentialsTest {

    @Test
    void credentialsAndSecurityDtosToString_doNotContainPasswordsOrTokens() {
        String cred = new Credentials("John.Smith", "topSecret1").toString();
        assertTrue(cred.contains("John.Smith"));
        assertFalse(cred.contains("topSecret1"));

        String loginReq = new LoginRequest("John.Smith", "topSecret1").toString();
        assertTrue(loginReq.contains("John.Smith"));
        assertFalse(loginReq.contains("topSecret1"));

        String loginResp = new LoginResponse("jwt.secret.token", "Bearer", 3600L).toString();
        assertTrue(loginResp.contains("Bearer"));
        assertFalse(loginResp.contains("jwt.secret.token"));

        String regResp = new RegistrationResponse("John.Smith", "topSecret1", "jwt.secret.token").toString();
        assertTrue(regResp.contains("John.Smith"));
        assertFalse(regResp.contains("topSecret1"));
        assertFalse(regResp.contains("jwt.secret.token"));

        String created = new CreatedProfile<>("profile", "topSecret1", "jwt.secret.token").toString();
        assertFalse(created.contains("topSecret1"));
        assertFalse(created.contains("jwt.secret.token"));
    }

    @Test
    void userAndTraineeToString_doNotContainPassword() {
        User user = new User("John", "Smith", "John.Smith", "topSecret1");

        assertFalse(user.toString().contains("topSecret1"));
        assertFalse(new Trainee(user, null, null).toString().contains("topSecret1"));
    }
}
