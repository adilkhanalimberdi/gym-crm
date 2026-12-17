package com.epam.workload.web.controller;

import com.epam.workload.dto.ActionType;
import com.epam.workload.dto.TrainerWorkloadRequest;
import com.epam.workload.repository.TrainerWorkloadRepository;
import com.epam.workload.web.logging.TransactionId;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Date;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TrainerWorkloadControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TrainerWorkloadRepository repository;

    @Value("${workload.security.jwt-secret}")
    private String jwtSecret;

    private String bearerToken;

    @BeforeEach
    void setUp() {
        repository.clear();
        var key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        bearerToken = "Bearer " + Jwts.builder()
                .subject("gym-crm")
                .issuedAt(new Date())
                .expiration(Date.from(Instant.now().plusSeconds(300)))
                .signWith(key)
                .compact();
    }

    @Test
    void rejectsRequestsWithoutValidJwt() throws Exception {
        mockMvc.perform(get("/api/v1/workloads/Anna.Lee"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/v1/workloads/Anna.Lee")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void allowsActuatorHealthWithoutJwt() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void updatesAndQueriesWorkloadWithTransactionIdPropagation() throws Exception {
        TrainerWorkloadRequest request = new TrainerWorkloadRequest(
                "Anna.Lee", "Anna", "Lee", true, LocalDate.of(2026, 6, 15), 90, ActionType.ADD
        );

        mockMvc.perform(post("/api/v1/workloads")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken)
                        .header(TransactionId.HEADER, "tx-12345")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(header().string(TransactionId.HEADER, "tx-12345"));

        mockMvc.perform(get("/api/v1/workloads/Anna.Lee")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trainerUsername").value("Anna.Lee"))
                .andExpect(jsonPath("$.years[0].year").value(2026))
                .andExpect(jsonPath("$.years[0].months[0].month").value(6))
                .andExpect(jsonPath("$.years[0].months[0].trainingSummaryDuration").value(90));

        mockMvc.perform(get("/api/v1/workloads/Anna.Lee/summary")
                        .param("year", "2026")
                        .param("month", "6")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trainingSummaryDuration").value(90));

        mockMvc.perform(get("/api/v1/workloads/search")
                        .param("firstName", "Anna")
                        .param("lastName", "Lee")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].trainerUsername").value("Anna.Lee"));
    }

    @Test
    void returns400OnInvalidPayloadAnd404OnMissingTrainer() throws Exception {
        TrainerWorkloadRequest invalid = new TrainerWorkloadRequest(
                "", "Anna", "Lee", true, LocalDate.of(2026, 6, 15), -10, ActionType.ADD
        );

        mockMvc.perform(post("/api/v1/workloads")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(get("/api/v1/workloads/Unknown.Trainer")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(get("/api/v1/workloads/Unknown.Trainer/summary")
                        .param("year", "2026")
                        .param("month", "99")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isBadRequest());
    }
}
