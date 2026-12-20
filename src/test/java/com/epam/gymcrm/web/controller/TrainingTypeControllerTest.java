package com.epam.gymcrm.web.controller;

import com.epam.gymcrm.mapper.GymCrmMapper;
import com.epam.gymcrm.service.TrainingTypeService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;

import static com.epam.gymcrm.web.support.TestData.JOHN;
import static com.epam.gymcrm.web.support.TestData.yoga;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TrainingTypeController.class)
@Import(GymCrmMapper.class)
class TrainingTypeControllerTest extends SecuredWebMvcTest {

    @MockitoBean
    private TrainingTypeService trainingTypeService;

    @Test
    @WithMockUser(username = JOHN, roles = "TRAINEE")
    void getTrainingTypes_returnsIdAndName() throws Exception {
        when(trainingTypeService.findAll()).thenReturn(List.of(yoga()));

        mvc.perform(get("/api/training-types"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(2))
                .andExpect(jsonPath("$[0].name").value("Yoga"));
    }

    @Test
    void getTrainingTypes_requiresAuthentication() throws Exception {
        mvc.perform(get("/api/training-types")).andExpect(status().isUnauthorized());
    }
}
