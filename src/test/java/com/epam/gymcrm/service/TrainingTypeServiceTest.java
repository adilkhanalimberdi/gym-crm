package com.epam.gymcrm.service;

import com.epam.gymcrm.dao.TrainingTypeDao;
import com.epam.gymcrm.model.TrainingType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TrainingTypeServiceTest {

    @Mock
    private TrainingTypeDao trainingTypeDao;
    @Mock
    private TrainingType yoga;
    @InjectMocks
    private TrainingTypeService service;

    @Test
    void findAll_returnsTypesFromDao() {
        when(trainingTypeDao.findAll()).thenReturn(List.of(yoga));

        assertEquals(List.of(yoga), service.findAll());
    }
}
