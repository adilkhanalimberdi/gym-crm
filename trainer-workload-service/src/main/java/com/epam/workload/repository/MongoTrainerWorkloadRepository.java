package com.epam.workload.repository;

import com.epam.workload.document.TrainerSummaryDocument;
import com.epam.workload.document.TrainerSummaryDocument.MonthRecord;
import com.epam.workload.document.TrainerSummaryDocument.YearRecord;
import com.epam.workload.dto.ActionType;
import com.epam.workload.dto.TrainerWorkloadRequest;
import com.epam.workload.model.TrainerWorkload;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Slf4j
@Repository
@RequiredArgsConstructor
@ConditionalOnProperty(name = "workload.storage.mode", havingValue = "mongo", matchIfMissing = true)
public class MongoTrainerWorkloadRepository implements TrainerWorkloadRepository {

    private static final int MAX_RETRIES = 3;

    private final TrainerSummaryMongoRepository mongoRepository;

    @Override
    public TrainerWorkload applyUpdate(TrainerWorkloadRequest request) {
        int year = request.trainingDate().getYear();
        int month = request.trainingDate().getMonthValue();

        for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {
            try {
                TrainerSummaryDocument document = mongoRepository.findByTrainerUsername(request.trainerUsername())
                        .orElseGet(() -> createNewDocument(request));

                document.setTrainerFirstName(request.trainerFirstName());
                document.setTrainerLastName(request.trainerLastName());
                document.setTrainerStatus(Boolean.TRUE.equals(request.isActive()));

                if (request.actionType() == ActionType.ADD) {
                    addDuration(document, year, month, request.trainingDuration());
                } else if (request.actionType() == ActionType.DELETE) {
                    subtractDuration(document, year, month, request.trainingDuration());
                }

                TrainerSummaryDocument saved = mongoRepository.save(document);
                log.debug(
                        "Saved MongoDB summary document for trainer '{}' ({}-{}, action={})",
                        saved.getTrainerUsername(),
                        year,
                        month,
                        request.actionType()
                );
                return toDomain(saved);
            } catch (OptimisticLockingFailureException ex) {
                log.warn(
                        "Optimistic locking conflict updating trainer '{}' (attempt {}/{})",
                        request.trainerUsername(),
                        attempt,
                        MAX_RETRIES
                );
                if (attempt == MAX_RETRIES) {
                    throw ex;
                }
            }
        }
        throw new IllegalStateException("Failed to update trainer workload in MongoDB");
    }

    @Override
    public Optional<TrainerWorkload> findByUsername(String trainerUsername) {
        log.debug("Querying MongoDB for trainer summary '{}'", trainerUsername);
        return mongoRepository.findByTrainerUsername(trainerUsername).map(this::toDomain);
    }

    @Override
    public List<TrainerWorkload> findByFirstNameAndLastName(String firstName, String lastName) {
        log.debug("Querying MongoDB by indexed firstName='{}' and lastName='{}'", firstName, lastName);
        return mongoRepository.findByTrainerFirstNameAndTrainerLastName(firstName, lastName).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public void clear() {
        mongoRepository.deleteAll();
    }

    private TrainerSummaryDocument createNewDocument(TrainerWorkloadRequest request) {
        log.debug("Creating new MongoDB summary document for trainer '{}'", request.trainerUsername());
        return TrainerSummaryDocument.builder()
                .trainerUsername(request.trainerUsername())
                .trainerFirstName(request.trainerFirstName())
                .trainerLastName(request.trainerLastName())
                .trainerStatus(Boolean.TRUE.equals(request.isActive()))
                .years(new ArrayList<>())
                .build();
    }

    private void addDuration(TrainerSummaryDocument document, int year, int month, int duration) {
        YearRecord yearRecord = document.getYears().stream()
                .filter(y -> y.getYear() == year)
                .findFirst()
                .orElseGet(() -> {
                    YearRecord created = new YearRecord(year, new ArrayList<>());
                    document.getYears().add(created);
                    document.getYears().sort(Comparator.comparingInt(YearRecord::getYear));
                    return created;
                });

        MonthRecord monthRecord = yearRecord.getMonths().stream()
                .filter(m -> m.getMonth() == month)
                .findFirst()
                .orElseGet(() -> {
                    MonthRecord created = new MonthRecord(month, 0);
                    yearRecord.getMonths().add(created);
                    yearRecord.getMonths().sort(Comparator.comparingInt(MonthRecord::getMonth));
                    return created;
                });

        monthRecord.setTrainingSummaryDuration(monthRecord.getTrainingSummaryDuration() + duration);
    }

    private void subtractDuration(TrainerSummaryDocument document, int year, int month, int duration) {
        Optional<YearRecord> yearOpt = document.getYears().stream()
                .filter(y -> y.getYear() == year)
                .findFirst();
        if (yearOpt.isEmpty()) {
            return;
        }
        YearRecord yearRecord = yearOpt.get();
        Optional<MonthRecord> monthOpt = yearRecord.getMonths().stream()
                .filter(m -> m.getMonth() == month)
                .findFirst();
        if (monthOpt.isEmpty()) {
            return;
        }
        MonthRecord monthRecord = monthOpt.get();
        int updated = Math.max(0, monthRecord.getTrainingSummaryDuration() - duration);
        if (updated == 0) {
            yearRecord.getMonths().remove(monthRecord);
            if (yearRecord.getMonths().isEmpty()) {
                document.getYears().remove(yearRecord);
            }
        } else {
            monthRecord.setTrainingSummaryDuration(updated);
        }
    }

    private TrainerWorkload toDomain(TrainerSummaryDocument doc) {
        TrainerWorkload workload = new TrainerWorkload(
                doc.getTrainerUsername(),
                doc.getTrainerFirstName(),
                doc.getTrainerLastName(),
                Boolean.TRUE.equals(doc.getTrainerStatus())
        );
        if (doc.getYears() != null) {
            for (YearRecord yearRecord : doc.getYears()) {
                if (yearRecord.getMonths() != null) {
                    for (MonthRecord monthRecord : yearRecord.getMonths()) {
                        workload.addDuration(
                                yearRecord.getYear(),
                                monthRecord.getMonth(),
                                monthRecord.getTrainingSummaryDuration()
                        );
                    }
                }
            }
        }
        return workload;
    }
}
