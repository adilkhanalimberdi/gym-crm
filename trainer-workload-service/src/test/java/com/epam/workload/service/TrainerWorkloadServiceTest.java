package com.epam.workload.service;

import com.epam.workload.dto.ActionType;
import com.epam.workload.dto.MonthlyWorkloadResponse;
import com.epam.workload.dto.TrainerWorkloadRequest;
import com.epam.workload.dto.TrainerWorkloadResponse;
import com.epam.workload.repository.InMemoryTrainerWorkloadRepository;
import com.epam.workload.web.error.TrainerWorkloadNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TrainerWorkloadServiceTest {

    private InMemoryTrainerWorkloadRepository repository;
    private TrainerWorkloadService service;

    @BeforeEach
    void setUp() {
        repository = new InMemoryTrainerWorkloadRepository();
        service = new TrainerWorkloadService(repository);
    }

    @Test
    void processWorkload_addsAndAggregatesMonthlyDuration() {
        service.processWorkload(new TrainerWorkloadRequest(
                "Anna.Lee", "Anna", "Lee", true, LocalDate.of(2026, 3, 10), 60, ActionType.ADD
        ));
        service.processWorkload(new TrainerWorkloadRequest(
                "Anna.Lee", "Anna", "Lee", true, LocalDate.of(2026, 3, 20), 45, ActionType.ADD
        ));
        service.processWorkload(new TrainerWorkloadRequest(
                "Anna.Lee", "Anna", "Lee", false, LocalDate.of(2026, 4, 5), 30, ActionType.ADD
        ));

        TrainerWorkloadResponse response = service.getTrainerWorkload("Anna.Lee");
        assertEquals("Anna.Lee", response.trainerUsername());
        assertEquals("Anna", response.trainerFirstName());
        assertEquals("Lee", response.trainerLastName());
        assertFalse(response.trainerStatus());
        assertEquals(1, response.years().size());
        assertEquals(2026, response.years().get(0).year());
        assertEquals(2, response.years().get(0).months().size());
        assertEquals(105, response.years().get(0).months().get(0).trainingSummaryDuration());
        assertEquals(30, response.years().get(0).months().get(1).trainingSummaryDuration());

        MonthlyWorkloadResponse march = service.getMonthlySummary("Anna.Lee", 2026, 3);
        assertEquals(105, march.trainingSummaryDuration());

        MonthlyWorkloadResponse emptyMonth = service.getMonthlySummary("Anna.Lee", 2025, 1);
        assertEquals(0, emptyMonth.trainingSummaryDuration());
    }

    @Test
    void processWorkload_deletesAndRemovesZeroEntries() {
        service.processWorkload(new TrainerWorkloadRequest(
                "Anna.Lee", "Anna", "Lee", true, LocalDate.of(2026, 5, 1), 60, ActionType.ADD
        ));
        service.processWorkload(new TrainerWorkloadRequest(
                "Anna.Lee", "Anna", "Lee", true, LocalDate.of(2026, 5, 1), 20, ActionType.DELETE
        ));

        assertEquals(40, service.getMonthlySummary("Anna.Lee", 2026, 5).trainingSummaryDuration());

        service.processWorkload(new TrainerWorkloadRequest(
                "Anna.Lee", "Anna", "Lee", true, LocalDate.of(2026, 5, 1), 50, ActionType.DELETE
        ));

        assertEquals(0, service.getMonthlySummary("Anna.Lee", 2026, 5).trainingSummaryDuration());
        assertTrue(service.getTrainerWorkload("Anna.Lee").years().isEmpty());
    }

    @Test
    void processWorkload_deleteOnUnknownTrainerOrMonthDoesNotFail() {
        service.processWorkload(new TrainerWorkloadRequest(
                "Ghost.Trainer", "Ghost", "Trainer", true, LocalDate.of(2026, 1, 1), 30, ActionType.DELETE
        ));
        assertEquals(0, service.getMonthlySummary("Ghost.Trainer", 2026, 1).trainingSummaryDuration());

        service.processWorkload(new TrainerWorkloadRequest(
                "Ghost.Trainer", "Ghost", "Trainer", true, LocalDate.of(2026, 2, 1), 40, ActionType.ADD
        ));
        service.processWorkload(new TrainerWorkloadRequest(
                "Ghost.Trainer", "Ghost", "Trainer", true, LocalDate.of(2026, 3, 1), 15, ActionType.DELETE
        ));
        assertEquals(40, service.getMonthlySummary("Ghost.Trainer", 2026, 2).trainingSummaryDuration());
    }

    @Test
    void getTrainerWorkload_throwsNotFoundForUnknownTrainer() {
        assertThrows(TrainerWorkloadNotFoundException.class, () -> service.getTrainerWorkload("Missing.Trainer"));
    }

    @Test
    void getMonthlySummary_validatesMonthRangeAndUnknownTrainer() {
        assertThrows(IllegalArgumentException.class, () -> service.getMonthlySummary("Anna.Lee", 2026, 0));
        assertThrows(IllegalArgumentException.class, () -> service.getMonthlySummary("Anna.Lee", 2026, 13));
        assertThrows(TrainerWorkloadNotFoundException.class, () -> service.getMonthlySummary("Missing.Trainer", 2026, 5));
    }
}
