package com.epam.gymcrm.web.controller;

import com.epam.gymcrm.dto.Credentials;
import com.epam.gymcrm.dto.response.LoginResponse;
import com.epam.gymcrm.exception.AccountLockedException;
import com.epam.gymcrm.exception.AuthenticationFailedException;
import com.epam.gymcrm.service.AuthenticationService;
import com.epam.gymcrm.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
class AuthControllerTest extends SecuredWebMvcTest {

    @MockitoBean
    private AuthenticationService authenticationService;
    @MockitoBean
    private UserService userService;

    @Test
    void login_returnsBearerJwt_whenCredentialsMatch() throws Exception {
        when(authenticationService.login(new Credentials("John.Smith", "secret")))
                .thenReturn(new LoginResponse("signed.jwt", "Bearer", 3600L));

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"John.Smith\",\"password\":\"secret\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.AUTHORIZATION, "Bearer signed.jwt"))
                .andExpect(jsonPath("$.token").value("signed.jwt"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(3600));
    }

    @Test
    void login_isUnauthorized_whenCredentialsDoNotMatch() throws Exception {
        when(authenticationService.login(any())).thenThrow(new AuthenticationFailedException());

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"John.Smith\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer realm=\"gym-crm\""))
                .andExpect(jsonPath("$.message").value("Invalid username or password"))
                .andExpect(jsonPath("$.path").value("/api/auth/login"));
    }

    @Test
    void login_isLockedWithRetryAfter_whenAccountIsBruteForceLocked() throws Exception {
        when(authenticationService.login(any())).thenThrow(new AccountLockedException(300L));

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"John.Smith\",\"password\":\"secret\"}"))
                .andExpect(status().isLocked())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, "300"))
                .andExpect(jsonPath("$.status").value(423));
    }

    @Test
    void login_requiresUsernameAndPassword() throws Exception {
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"John.Smith\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", org.hamcrest.Matchers.containsString("password")));

        verifyNoInteractions(authenticationService);
    }

    @Test
    @WithMockUser(username = "John.Smith", roles = "TRAINEE")
    void changePassword_passesAuthenticatedUserAndPasswords() throws Exception {
        mvc.perform(put("/api/auth/password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"John.Smith\",\"oldPassword\":\"secret\",\"newPassword\":\"fresh\"}"))
                .andExpect(status().isOk());

        verify(userService).changePassword("John.Smith", "secret", "fresh");
    }

    @Test
    void changePassword_requiresAuthentication() throws Exception {
        mvc.perform(put("/api/auth/password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"John.Smith\",\"oldPassword\":\"secret\",\"newPassword\":\"fresh\"}"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(userService);
    }

    @Test
    @WithMockUser(username = "John.Smith", roles = "TRAINEE")
    void changePassword_isForbidden_forAnotherUser() throws Exception {
        mvc.perform(put("/api/auth/password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"Anna.Lee\",\"oldPassword\":\"secret\",\"newPassword\":\"fresh\"}"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(userService);
    }

    @Test
    @WithMockUser(username = "John.Smith", roles = "TRAINEE")
    void changePassword_requiresAllFields() throws Exception {
        mvc.perform(put("/api/auth/password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"John.Smith\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", org.hamcrest.Matchers.containsString("oldPassword")))
                .andExpect(jsonPath("$.message", org.hamcrest.Matchers.containsString("newPassword")));

        verifyNoInteractions(userService);
    }

    @Test
    @WithMockUser(username = "John.Smith", roles = "TRAINEE")
    void changePassword_isUnauthorized_whenOldPasswordIsWrong() throws Exception {
        doThrow(new AuthenticationFailedException()).when(userService).changePassword(any(), any(), any());

        mvc.perform(put("/api/auth/password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"John.Smith\",\"oldPassword\":\"wrong\",\"newPassword\":\"fresh\"}"))
                .andExpect(status().isUnauthorized());
    }
}
