package com.epam.gymcrm.web;

import com.epam.gymcrm.dao.UserDao;
import com.epam.gymcrm.model.User;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import static com.epam.gymcrm.web.support.TestData.bearer;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end verification of Spring Security: BCrypt hashing, JWT auth, brute-force lock, logout, and CORS. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:security-it;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
@ActiveProfiles("test")
@AutoConfigureMockMvc
class SpringSecurityIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private UserDao userDao;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private TransactionTemplate transactionTemplate;

    @Test
    void registrationStoresSaltedBcryptHash_andIssuesWorkingBearerJwt() throws Exception {
        String responseJson = mvc.perform(post("/api/trainees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Alice\",\"lastName\":\"Walker\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.AUTHORIZATION, containsString("Bearer ")))
                .andReturn().getResponse().getContentAsString();

        JsonNode created = json.readTree(responseJson);
        String username = created.get("username").asText();
        String rawPassword = created.get("password").asText();
        String token = created.get("token").asText();

        User persisted = transactionTemplate.execute(
                status -> userDao.findByUsername(username).orElseThrow()
        );
        assertNotEquals(rawPassword, persisted.getPassword());
        assertTrue(persisted.getPassword().startsWith("$2a$") || persisted.getPassword().startsWith("$2b$"));
        assertTrue(passwordEncoder.matches(rawPassword, persisted.getPassword()));

        // Salted hashes for identical passwords differ
        assertNotEquals(persisted.getPassword(), passwordEncoder.encode(rawPassword));

        // Token returned on registration authenticates protected endpoints
        mvc.perform(get("/api/trainees/" + username).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username));
    }

    @Test
    void bruteForceProtector_locksAccountAfterThreeFailedLogins() throws Exception {
        String responseJson = mvc.perform(post("/api/trainers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Bob\",\"lastName\":\"Brute\",\"specializationId\":1}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        JsonNode created = json.readTree(responseJson);
        String username = created.get("username").asText();
        String validPassword = created.get("password").asText();
        String wrongBody = "{\"username\":\"" + username + "\",\"password\":\"wrong-pass\"}";
        String validBody = "{\"username\":\"" + username + "\",\"password\":\"" + validPassword + "\"}";

        for (int attempt = 1; attempt <= 3; attempt++) {
            mvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(wrongBody))
                    .andExpect(status().isUnauthorized());
        }

        // 4th attempt is blocked for 5 minutes even with the valid password
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isLocked())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.status").value(423));
    }

    @Test
    void logout_revokesBearerJwt_soSubsequentRequestsAreRejected() throws Exception {
        String regJson = mvc.perform(post("/api/trainees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Carol\",\"lastName\":\"Logout\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode created = json.readTree(regJson);
        String username = created.get("username").asText();
        String password = created.get("password").asText();

        String loginJson = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String jwt = json.readTree(loginJson).get("token").asText();

        mvc.perform(get("/api/trainees/" + username).header(HttpHeaders.AUTHORIZATION, bearer(jwt)))
                .andExpect(status().isOk());

        // Logout without token is rejected
        mvc.perform(post("/api/auth/logout"))
                .andExpect(status().isUnauthorized());

        // Logout with valid Bearer token succeeds
        mvc.perform(post("/api/auth/logout").header(HttpHeaders.AUTHORIZATION, bearer(jwt)))
                .andExpect(status().isOk());

        // Same token can no longer access protected endpoints or log out again
        mvc.perform(get("/api/trainees/" + username).header(HttpHeaders.AUTHORIZATION, bearer(jwt)))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/logout").header(HttpHeaders.AUTHORIZATION, bearer(jwt)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void corsPolicy_allowsConfiguredOrigin_andRejectsUnknownOrigin() throws Exception {
        mvc.perform(options("/api/trainees")
                        .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization,Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:3000"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, containsString("POST")));

        mvc.perform(options("/api/trainees")
                        .header(HttpHeaders.ORIGIN, "http://untrusted.example.com")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void openApiSpec_isPublicAndDocumentsBearerAuthAndLogout() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("bearerAuth")))
                .andExpect(content().string(containsString("/api/auth/logout")));
    }
}
