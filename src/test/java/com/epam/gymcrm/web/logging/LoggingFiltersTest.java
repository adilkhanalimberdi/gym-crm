package com.epam.gymcrm.web.logging;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.epam.gymcrm.dto.response.LoginResponse;
import com.epam.gymcrm.exception.AuthenticationFailedException;
import com.epam.gymcrm.security.JwtService;
import com.epam.gymcrm.security.SecurityConfig;
import com.epam.gymcrm.security.TokenBlacklistService;
import com.epam.gymcrm.service.AuthenticationService;
import com.epam.gymcrm.service.UserService;
import com.epam.gymcrm.web.controller.AuthController;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import(SecurityConfig.class)
class LoggingFiltersTest {

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private AuthenticationService authenticationService;
    @MockitoBean
    private UserService userService;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private TokenBlacklistService tokenBlacklistService;
    @MockitoBean
    private UserDetailsService userDetailsService;

    private final Logger restLogger = (Logger) LoggerFactory.getLogger(RestCallLoggingFilter.class);
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
    private Level originalLevel;

    @BeforeEach
    void attachAppender() {
        originalLevel = restLogger.getLevel();
        restLogger.setLevel(Level.INFO);
        appender.start();
        restLogger.addAppender(appender);
        when(authenticationService.login(any()))
                .thenReturn(new LoginResponse("super.secret.jwt", "Bearer", 3600L));
    }

    @AfterEach
    void detachAppender() {
        restLogger.detachAppender(appender);
        restLogger.setLevel(originalLevel);
    }

    @Test
    void everyResponseCarriesAGeneratedTransactionId() throws Exception {
        String id = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"u\",\"password\":\"p\"}"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Transaction-Id"))
                .andReturn().getResponse().getHeader("X-Transaction-Id");

        assertNotNull(id);
        assertEquals(36, id.length());
        assertNull(TransactionId.current(), "the id must not leak to the next request on the same thread");
    }

    @Test
    void harmlessTransactionIdFromTheCallerIsReused() throws Exception {
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"u\",\"password\":\"p\"}")
                        .header("X-Transaction-Id", "flow-42"))
                .andExpect(header().string("X-Transaction-Id", "flow-42"));
    }

    @Test
    void suspiciousTransactionIdIsReplaced() throws Exception {
        String id = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"u\",\"password\":\"p\"}")
                        .header("X-Transaction-Id", "fake\nINFO forged line"))
                .andReturn().getResponse().getHeader("X-Transaction-Id");

        assertEquals(36, id.length());
    }

    @Test
    void successfulLoginIsLoggedWithoutPasswordOrToken() throws Exception {
        restLogger.setLevel(Level.DEBUG);
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"John.Smith\",\"password\":\"topSecret1\"}"))
                .andExpect(status().isOk());

        assertEquals(2, appender.list.size());
        assertTrue(appender.list.get(0).getFormattedMessage().contains("POST /api/auth/login -> 200"));
        String debugLine = appender.list.get(1).getFormattedMessage();
        assertTrue(debugLine.contains("\"password\":\"***\""));
        assertTrue(debugLine.contains("\"token\":\"***\""));
        assertFalse(debugLine.contains("topSecret1"));
        assertFalse(debugLine.contains("super.secret.jwt"));
    }

    @Test
    @WithMockUser(username = "John.Smith", roles = "TRAINEE")
    void failedCallIsLoggedAsWarningWithoutBodies() throws Exception {
        doThrow(new AuthenticationFailedException())
                .when(userService).changePassword(any(), any(), any());

        mvc.perform(put("/api/auth/password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"John.Smith\",\"oldPassword\":\"oldSecret1\",\"newPassword\":\"newSecret2\"}"));

        ILoggingEvent event = onlyEvent();
        String message = event.getFormattedMessage();
        assertEquals(Level.WARN, event.getLevel());
        assertTrue(message.contains("PUT /api/auth/password -> 401"));
        assertFalse(message.contains("John.Smith"));
        assertFalse(message.contains("oldSecret1"));
        assertFalse(message.contains("Invalid username or password"));
    }

    @Test
    @WithMockUser(username = "John.Smith", roles = "TRAINEE")
    void bodiesAreLoggedAtDebugWithMaskedPasswords() throws Exception {
        restLogger.setLevel(Level.DEBUG);
        doThrow(new AuthenticationFailedException())
                .when(userService).changePassword(any(), any(), any());

        mvc.perform(put("/api/auth/password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"John.Smith\",\"oldPassword\":\"oldSecret1\",\"newPassword\":\"newSecret2\"}"));

        assertEquals(2, appender.list.size());
        ILoggingEvent bodies = appender.list.get(1);
        String message = bodies.getFormattedMessage();
        assertEquals(Level.DEBUG, bodies.getLevel());
        assertTrue(message.contains("Invalid username or password"));
        assertTrue(message.contains("\"oldPassword\":\"***\""));
        assertFalse(message.contains("oldSecret1"));
        assertFalse(message.contains("newSecret2"));
    }

    @Test
    void nonApiRequestsAreNotLogged() throws Exception {
        mvc.perform(get("/something-else"));

        assertTrue(appender.list.isEmpty());
    }

    private ILoggingEvent onlyEvent() {
        List<ILoggingEvent> events = appender.list;
        assertEquals(1, events.size());
        return events.get(0);
    }
}
