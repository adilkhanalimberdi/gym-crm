package com.epam.gymcrm.cucumber;

import com.epam.gymcrm.dto.request.AddTrainingRequest;
import com.epam.gymcrm.dto.request.ChangePasswordRequest;
import com.epam.gymcrm.dto.request.RegisterTraineeRequest;
import com.epam.gymcrm.dto.request.RegisterTrainerRequest;
import com.epam.gymcrm.dto.response.RegistrationResponse;
import com.epam.gymcrm.workload.TrainerWorkloadRequest;
import com.epam.gymcrm.workload.WorkloadActionType;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.jms.core.MessagePostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

public class GymCrmStepDefinitions {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JmsTemplate jmsTemplate;

    private RegistrationResponse traineeCreds;
    private RegistrationResponse otherTraineeCreds;
    private RegistrationResponse trainerCreds;
    private int lastStatus;

    @Before
    public void resetMocks() {
        reset(jmsTemplate);
    }

    @Given("a newly registered trainee {string} {string}")
    public void registerTrainee(String firstName, String lastName) throws Exception {
        RegisterTraineeRequest request = new RegisterTraineeRequest(
                firstName, lastName, LocalDate.of(1995, 5, 10), "Main St 1"
        );
        MvcResult result = mockMvc.perform(post("/api/trainees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andReturn();
        assertEquals(201, result.getResponse().getStatus());
        traineeCreds = objectMapper.readValue(result.getResponse().getContentAsString(), RegistrationResponse.class);
    }

    @Given("another registered trainee {string} {string}")
    public void registerOtherTrainee(String firstName, String lastName) throws Exception {
        RegisterTraineeRequest request = new RegisterTraineeRequest(
                firstName, lastName, LocalDate.of(1994, 4, 4), "Side St 2"
        );
        MvcResult result = mockMvc.perform(post("/api/trainees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andReturn();
        assertEquals(201, result.getResponse().getStatus());
        otherTraineeCreds = objectMapper.readValue(result.getResponse().getContentAsString(), RegistrationResponse.class);
    }

    @Given("a newly registered trainer {string} {string} with specialization {long}")
    public void registerTrainer(String firstName, String lastName, Long specializationId) throws Exception {
        RegisterTrainerRequest request = new RegisterTrainerRequest(firstName, lastName, specializationId);
        MvcResult result = mockMvc.perform(post("/api/trainers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andReturn();
        assertEquals(201, result.getResponse().getStatus());
        trainerCreds = objectMapper.readValue(result.getResponse().getContentAsString(), RegistrationResponse.class);
    }

    @When("the trainee logs in with valid credentials")
    public void loginWithValidCredentials() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/auth/login")
                        .param("username", traineeCreds.username())
                        .param("password", traineeCreds.password()))
                .andReturn();
        lastStatus = result.getResponse().getStatus();
    }

    @When("the trainee logs in with password {string}")
    public void loginWithSpecificPassword(String password) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/auth/login")
                        .param("username", traineeCreds.username())
                        .param("password", password))
                .andReturn();
        lastStatus = result.getResponse().getStatus();
    }

    @When("an unauthenticated client requests the trainee profile")
    public void requestProfileWithoutAuth() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/trainees/{username}", traineeCreds.username()))
                .andReturn();
        lastStatus = result.getResponse().getStatus();
    }

    @When("the trainee changes password to {string}")
    public void changePassword(String newPassword) throws Exception {
        ChangePasswordRequest request = new ChangePasswordRequest(
                traineeCreds.username(), traineeCreds.password(), newPassword
        );
        MvcResult result = mockMvc.perform(put("/api/auth/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andReturn();
        lastStatus = result.getResponse().getStatus();
    }

    @When("the trainee adds a training {string} on {string} with duration {int}")
    public void traineeAddsTraining(String name, String date, int duration) throws Exception {
        AddTrainingRequest request = new AddTrainingRequest(
                traineeCreds.username(),
                trainerCreds.username(),
                name,
                LocalDate.parse(date),
                duration
        );
        MvcResult result = mockMvc.perform(post("/api/trainings")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth(traineeCreds))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andReturn();
        lastStatus = result.getResponse().getStatus();
    }

    @When("the other trainee attempts to add a training {string} for the first trainee")
    public void otherTraineeAddsTraining(String name) throws Exception {
        AddTrainingRequest request = new AddTrainingRequest(
                traineeCreds.username(),
                trainerCreds.username(),
                name,
                LocalDate.of(2026, 7, 15),
                45
        );
        MvcResult result = mockMvc.perform(post("/api/trainings")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth(otherTraineeCreds))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andReturn();
        lastStatus = result.getResponse().getStatus();
    }

    @When("the trainee deletes their own profile")
    public void traineeDeletesOwnProfile() throws Exception {
        MvcResult result = mockMvc.perform(delete("/api/trainees/{username}", traineeCreds.username())
                        .header(HttpHeaders.AUTHORIZATION, basicAuth(traineeCreds)))
                .andReturn();
        lastStatus = result.getResponse().getStatus();
    }

    @Then("the HTTP response status should be {int}")
    public void verifyHttpStatus(int expectedStatus) {
        assertEquals(expectedStatus, lastStatus);
    }

    @Then("a JMS {string} workload event with duration {int} should be published for the trainer")
    public void verifyJmsWorkloadEventPublished(String action, int expectedDuration) {
        ArgumentCaptor<TrainerWorkloadRequest> captor = ArgumentCaptor.forClass(TrainerWorkloadRequest.class);
        verify(jmsTemplate, atLeastOnce()).convertAndSend(
                eq("trainer.workload.queue.test"),
                captor.capture(),
                any(MessagePostProcessor.class)
        );
        List<TrainerWorkloadRequest> captured = captor.getAllValues();
        WorkloadActionType expectedAction = WorkloadActionType.valueOf(action);
        boolean matched = captured.stream().anyMatch(evt ->
                evt.trainerUsername().equals(trainerCreds.username())
                        && evt.actionType() == expectedAction
                        && evt.trainingDuration() == expectedDuration
        );
        assertTrue(matched, "Expected JMS event " + action + " with duration " + expectedDuration + " in " + captured);
    }

    @Then("no JMS workload event should be published")
    public void verifyNoJmsEventPublished() {
        verify(jmsTemplate, never()).convertAndSend(any(String.class), any(), any(MessagePostProcessor.class));
    }

    private static String basicAuth(RegistrationResponse creds) {
        String raw = creds.username() + ":" + creds.password();
        return "Basic " + Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }
}
