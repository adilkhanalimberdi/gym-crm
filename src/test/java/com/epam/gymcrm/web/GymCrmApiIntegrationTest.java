package com.epam.gymcrm.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static com.epam.gymcrm.web.support.TestData.bearer;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Walks through the whole API against the real services, Spring Security, and the in-memory database. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:api-it;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
@ActiveProfiles("test")
@AutoConfigureMockMvc
class GymCrmApiIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;

    private record RegisteredAccount(String username, String password, String authHeader) {
    }

    private JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private RegisteredAccount registerTrainee(String first, String last) throws Exception {
        return register("/api/trainees", "{\"firstName\":\"" + first + "\",\"lastName\":\"" + last
                + "\",\"dateOfBirth\":\"1992-07-20\",\"address\":\"7 River Road\"}");
    }

    private RegisteredAccount registerTrainer(String first, String last, int specializationId) throws Exception {
        return register("/api/trainers", "{\"firstName\":\"" + first + "\",\"lastName\":\"" + last
                + "\",\"specializationId\":" + specializationId + "}");
    }

    private RegisteredAccount register(String url, String content) throws Exception {
        JsonNode created = body(mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(content))
                .andExpect(status().isCreated()));
        String token = created.get("token").asText();
        assertFalse(token.isBlank());
        return new RegisteredAccount(
                created.get("username").asText(),
                created.get("password").asText(),
                bearer(token)
        );
    }

    @Test
    void traineeAndTrainerJourney() throws Exception {
        RegisteredAccount trainer = registerTrainer("Anna", "Lee", 2);
        RegisteredAccount trainee = registerTrainee("John", "Smith");
        String trainerName = trainer.username();
        String traineeName = trainee.username();
        assertEquals("John.Smith", traineeName);

        // the generated username gets a serial number when it is taken
        assertEquals("John.Smith1", registerTrainee("John", "Smith").username());

        mvc.perform(get("/api/training-types").header(HttpHeaders.AUTHORIZATION, trainee.authHeader()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[1].name").value("Yoga"));

        mvc.perform(get("/api/trainees/" + traineeName + "/unassigned-trainers")
                        .header(HttpHeaders.AUTHORIZATION, trainee.authHeader()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value(trainerName))
                .andExpect(jsonPath("$[0].specialization.name").value("Yoga"));

        mvc.perform(put("/api/trainees/" + traineeName + "/trainers")
                        .header(HttpHeaders.AUTHORIZATION, trainee.authHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"trainers\":[{\"username\":\"" + trainerName + "\"}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value(trainerName));

        mvc.perform(get("/api/trainees/" + traineeName + "/unassigned-trainers")
                        .header(HttpHeaders.AUTHORIZATION, trainee.authHeader()))
                .andExpect(jsonPath("$").isEmpty());

        mvc.perform(get("/api/trainees/" + traineeName)
                        .header(HttpHeaders.AUTHORIZATION, trainee.authHeader()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.address").value("7 River Road"))
                .andExpect(jsonPath("$.isActive").value(true))
                .andExpect(jsonPath("$.trainers[0].username").value(trainerName));

        mvc.perform(get("/api/trainers/" + trainerName)
                        .header(HttpHeaders.AUTHORIZATION, trainer.authHeader()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trainees[0].username").value(traineeName));

        mvc.perform(post("/api/trainings")
                        .header(HttpHeaders.AUTHORIZATION, trainee.authHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"traineeUsername\":\"" + traineeName + "\",\"trainerUsername\":\"" + trainerName
                                + "\",\"trainingName\":\"Morning Yoga\",\"trainingDate\":\"2026-11-02\",\"duration\":60}"))
                .andExpect(status().isOk());

        mvc.perform(get("/api/trainees/" + traineeName + "/trainings")
                        .header(HttpHeaders.AUTHORIZATION, trainee.authHeader())
                        .param("periodFrom", "2026-11-01").param("trainingType", "Yoga"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].trainerName").value("Anna Lee"));
        mvc.perform(get("/api/trainers/" + trainerName + "/trainings")
                        .header(HttpHeaders.AUTHORIZATION, trainer.authHeader())
                        .param("periodTo", "2026-10-31"))
                .andExpect(jsonPath("$").isEmpty());

        // deactivation is not idempotent
        String deactivate = "{\"isActive\":false}";
        mvc.perform(patch("/api/users/" + traineeName + "/activation")
                        .header(HttpHeaders.AUTHORIZATION, trainee.authHeader())
                        .contentType(MediaType.APPLICATION_JSON).content(deactivate))
                .andExpect(status().isOk());
        mvc.perform(patch("/api/users/" + traineeName + "/activation")
                        .header(HttpHeaders.AUTHORIZATION, trainee.authHeader())
                        .contentType(MediaType.APPLICATION_JSON).content(deactivate))
                .andExpect(status().isConflict());

        mvc.perform(put("/api/trainers/" + trainerName)
                        .header(HttpHeaders.AUTHORIZATION, trainer.authHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Annie\",\"lastName\":\"Lee\",\"isActive\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Annie"))
                .andExpect(jsonPath("$.specialization.name").value("Yoga"))
                .andExpect(jsonPath("$.trainees[0].username").value(traineeName));

        mvc.perform(delete("/api/trainees/" + traineeName)
                        .header(HttpHeaders.AUTHORIZATION, trainee.authHeader()))
                .andExpect(status().isOk());
        mvc.perform(get("/api/trainees/" + traineeName)
                        .header(HttpHeaders.AUTHORIZATION, trainee.authHeader()))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/trainers/" + trainerName + "/trainings")
                        .header(HttpHeaders.AUTHORIZATION, trainer.authHeader()))
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void loginAndPasswordChange() throws Exception {
        RegisteredAccount account = registerTrainer("Mark", "Taylor", 1);

        JsonNode loginBody = body(mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + account.username() + "\",\"password\":\"" + account.password() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer")));
        String authHeader = bearer(loginBody.get("token").asText());

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + account.username() + "\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());

        mvc.perform(put("/api/auth/password")
                        .header(HttpHeaders.AUTHORIZATION, authHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + account.username() + "\",\"oldPassword\":\"" + account.password()
                                + "\",\"newPassword\":\"brandNew1\"}"))
                .andExpect(status().isOk());

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + account.username() + "\",\"password\":\"" + account.password() + "\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + account.username() + "\",\"password\":\"brandNew1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void trainerCannotBeRegisteredWithUnknownSpecialization_andErrorsCarryTransactionId() throws Exception {
        mvc.perform(post("/api/trainers").header("X-Transaction-Id", "it-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Anna\",\"lastName\":\"Lee\",\"specializationId\":999}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.transactionId").value("it-1"))
                .andExpect(jsonPath("$.message").value("Training type '999' was not found"));
    }
}
