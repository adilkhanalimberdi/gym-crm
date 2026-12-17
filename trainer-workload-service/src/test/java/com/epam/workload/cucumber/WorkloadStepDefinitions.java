package com.epam.workload.cucumber;

import com.epam.workload.dto.ActionType;
import com.epam.workload.dto.TrainerWorkloadRequest;
import com.epam.workload.messaging.DeadLetterMessage;
import com.epam.workload.messaging.TrainerWorkloadMessageListener;
import com.epam.workload.repository.TrainerWorkloadRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.jms.core.MessagePostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

public class WorkloadStepDefinitions {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TrainerWorkloadRepository repository;

    @Autowired
    private TrainerWorkloadMessageListener messageListener;

    @Autowired
    private JmsTemplate jmsTemplate;

    @Value("${workload.security.jwt-secret}")
    private String jwtSecret;

    private String authHeader;
    private int lastStatus;
    private String lastBody;

    @Before
    public void cleanState() {
        repository.clear();
        reset(jmsTemplate);
        authHeader = null;
        lastStatus = 0;
        lastBody = "";
    }

    @Given("a valid service JWT token")
    public void validJwt() {
        var key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        authHeader = "Bearer " + Jwts.builder()
                .subject("gym-crm")
                .issuedAt(new Date())
                .expiration(Date.from(Instant.now().plusSeconds(300)))
                .signWith(key)
                .compact();
    }

    @Given("an invalid service JWT token")
    public void invalidJwt() {
        authHeader = "Bearer invalid.jwt.token";
    }

    @Given("no authorization header")
    public void noAuthHeader() {
        authHeader = null;
    }

    @When("I post a {string} workload for trainer {string} named {string} {string} on {string} with duration {int}")
    public void postWorkload(
            String action,
            String username,
            String firstName,
            String lastName,
            String date,
            int duration
    ) throws Exception {
        TrainerWorkloadRequest request = new TrainerWorkloadRequest(
                username,
                firstName,
                lastName,
                true,
                LocalDate.parse(date),
                duration,
                ActionType.valueOf(action)
        );
        var reqBuilder = post("/api/v1/workloads")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request));
        if (authHeader != null) {
            reqBuilder.header(HttpHeaders.AUTHORIZATION, authHeader);
        }
        MvcResult result = mockMvc.perform(reqBuilder).andReturn();
        lastStatus = result.getResponse().getStatus();
        lastBody = result.getResponse().getContentAsString();
    }

    @When("I query monthly summary for trainer {string} year {int} month {int}")
    public void queryMonthlySummary(String username, int year, int month) throws Exception {
        var reqBuilder = get("/api/v1/workloads/{username}/summary", username)
                .param("year", String.valueOf(year))
                .param("month", String.valueOf(month));
        if (authHeader != null) {
            reqBuilder.header(HttpHeaders.AUTHORIZATION, authHeader);
        }
        MvcResult result = mockMvc.perform(reqBuilder).andReturn();
        lastStatus = result.getResponse().getStatus();
        lastBody = result.getResponse().getContentAsString();
    }

    @When("I query full workload for trainer {string}")
    public void queryFullWorkload(String username) throws Exception {
        var reqBuilder = get("/api/v1/workloads/{username}", username);
        if (authHeader != null) {
            reqBuilder.header(HttpHeaders.AUTHORIZATION, authHeader);
        }
        MvcResult result = mockMvc.perform(reqBuilder).andReturn();
        lastStatus = result.getResponse().getStatus();
        lastBody = result.getResponse().getContentAsString();
    }

    @When("a JMS {string} workload message arrives for trainer {string} named {string} {string} on {string} with duration {int}")
    public void jmsMessageArrives(
            String action,
            String username,
            String firstName,
            String lastName,
            String date,
            int duration
    ) {
        TrainerWorkloadRequest request = new TrainerWorkloadRequest(
                username,
                firstName,
                lastName,
                true,
                LocalDate.parse(date),
                duration,
                ActionType.valueOf(action)
        );
        messageListener.onWorkloadMessage(request, "bdd-tx-1", authHeader);
    }

    @Then("the response status should be {int}")
    public void verifyStatus(int expectedStatus) {
        assertEquals(expectedStatus, lastStatus);
    }

    @Then("the monthly summary duration should be {int}")
    public void verifyMonthlyDuration(int expectedDuration) throws Exception {
        JsonNode json = objectMapper.readTree(lastBody);
        assertEquals(expectedDuration, json.get("trainingSummaryDuration").asInt());
    }

    @Then("the message should be routed to the dead letter queue")
    public void verifyRoutedToDlq() {
        verify(jmsTemplate).convertAndSend(
                eq("trainer.workload.dlq.test"),
                any(DeadLetterMessage.class),
                any(MessagePostProcessor.class)
        );
    }
}
