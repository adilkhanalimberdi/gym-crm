package com.epam.workload.repository;

import com.epam.workload.document.TrainerSummaryDocument;
import com.epam.workload.dto.ActionType;
import com.epam.workload.dto.TrainerWorkloadRequest;
import com.epam.workload.model.TrainerWorkload;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MongoTrainerWorkloadRepositoryTest {

    private TrainerSummaryMongoRepository mongoRepository;
    private MongoTrainerWorkloadRepository repository;
    private Map<String, TrainerSummaryDocument> store;

    @BeforeEach
    void setUp() {
        store = new HashMap<>();
        mongoRepository = mock(TrainerSummaryMongoRepository.class);
        when(mongoRepository.findByTrainerUsername(any())).thenAnswer(inv ->
                Optional.ofNullable(store.get(inv.getArgument(0))));
        when(mongoRepository.save(any(TrainerSummaryDocument.class))).thenAnswer(inv -> {
            TrainerSummaryDocument doc = inv.getArgument(0);
            store.put(doc.getTrainerUsername(), doc);
            return doc;
        });
        when(mongoRepository.findByTrainerFirstNameAndTrainerLastName(any(), any())).thenAnswer(inv -> {
            String first = inv.getArgument(0);
            String last = inv.getArgument(1);
            return store.values().stream()
                    .filter(d -> d.getTrainerFirstName().equals(first) && d.getTrainerLastName().equals(last))
                    .toList();
        });
        repository = new MongoTrainerWorkloadRepository(mongoRepository);
    }

    @Test
    void documentHasExpectedMongoAnnotationsAndCompoundIndex() {
        Document doc = TrainerSummaryDocument.class.getAnnotation(Document.class);
        CompoundIndex index = TrainerSummaryDocument.class.getAnnotation(CompoundIndex.class);

        assertNotNull(doc);
        assertEquals("trainer_training_summaries", doc.collection());
        assertNotNull(index);
        assertTrue(index.def().contains("trainerFirstName"));
        assertTrue(index.def().contains("trainerLastName"));
    }

    @Test
    void applyUpdate_createsUpdatesAndDeletesMonthlyDurationsInMongoDocument() {
        repository.applyUpdate(new TrainerWorkloadRequest(
                "Anna.Lee", "Anna", "Lee", true, LocalDate.of(2026, 3, 10), 60, ActionType.ADD
        ));
        repository.applyUpdate(new TrainerWorkloadRequest(
                "Anna.Lee", "Anna", "Lee", true, LocalDate.of(2026, 3, 25), 30, ActionType.ADD
        ));

        TrainerWorkload afterAdd = repository.findByUsername("Anna.Lee").orElseThrow();
        assertEquals(90, afterAdd.getMonthlyDuration(2026, 3));

        List<TrainerWorkload> byName = repository.findByFirstNameAndLastName("Anna", "Lee");
        assertEquals(1, byName.size());
        assertEquals("Anna.Lee", byName.get(0).getTrainerUsername());

        repository.applyUpdate(new TrainerWorkloadRequest(
                "Anna.Lee", "Anna", "Lee", true, LocalDate.of(2026, 3, 25), 40, ActionType.DELETE
        ));
        assertEquals(50, repository.findByUsername("Anna.Lee").orElseThrow().getMonthlyDuration(2026, 3));

        repository.applyUpdate(new TrainerWorkloadRequest(
                "Anna.Lee", "Anna", "Lee", true, LocalDate.of(2026, 3, 25), 60, ActionType.DELETE
        ));
        assertEquals(0, repository.findByUsername("Anna.Lee").orElseThrow().getMonthlyDuration(2026, 3));
        assertTrue(store.get("Anna.Lee").getYears().isEmpty());
    }

    @Test
    void applyUpdate_retriesOnOptimisticLockConflictAndFailsAfterMaxRetries() {
        AtomicInteger attempts = new AtomicInteger();
        when(mongoRepository.save(any(TrainerSummaryDocument.class))).thenAnswer(inv -> {
            if (attempts.incrementAndGet() < 2) {
                throw new OptimisticLockingFailureException("concurrent update");
            }
            TrainerSummaryDocument doc = inv.getArgument(0);
            store.put(doc.getTrainerUsername(), doc);
            return doc;
        });

        TrainerWorkload result = repository.applyUpdate(new TrainerWorkloadRequest(
                "Mark.Taylor", "Mark", "Taylor", true, LocalDate.of(2026, 5, 1), 45, ActionType.ADD
        ));
        assertEquals(45, result.getMonthlyDuration(2026, 5));
        assertEquals(2, attempts.get());

        when(mongoRepository.save(any(TrainerSummaryDocument.class)))
                .thenThrow(new OptimisticLockingFailureException("persistent conflict"));
        assertThrows(OptimisticLockingFailureException.class, () ->
                repository.applyUpdate(new TrainerWorkloadRequest(
                        "Mark.Taylor", "Mark", "Taylor", true, LocalDate.of(2026, 5, 2), 30, ActionType.ADD
                ))
        );
    }
}
