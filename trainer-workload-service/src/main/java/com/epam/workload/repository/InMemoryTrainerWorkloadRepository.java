package com.epam.workload.repository;

import com.epam.workload.dto.ActionType;
import com.epam.workload.dto.TrainerWorkloadRequest;
import com.epam.workload.model.TrainerWorkload;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Repository
public class InMemoryTrainerWorkloadRepository implements TrainerWorkloadRepository {

    private final ConcurrentHashMap<String, TrainerWorkload> storage = new ConcurrentHashMap<>();

    @Override
    public TrainerWorkload applyUpdate(TrainerWorkloadRequest request) {
        int year = request.trainingDate().getYear();
        int month = request.trainingDate().getMonthValue();

        return storage.compute(request.trainerUsername(), (username, existing) -> {
            TrainerWorkload workload = existing;
            if (workload == null) {
                log.debug("Creating new in-memory workload record for trainer '{}'", username);
                workload = new TrainerWorkload(
                        request.trainerUsername(),
                        request.trainerFirstName(),
                        request.trainerLastName(),
                        Boolean.TRUE.equals(request.isActive())
                );
            } else {
                workload.setTrainerFirstName(request.trainerFirstName());
                workload.setTrainerLastName(request.trainerLastName());
                workload.setTrainerStatus(Boolean.TRUE.equals(request.isActive()));
            }

            if (request.actionType() == ActionType.ADD) {
                workload.addDuration(year, month, request.trainingDuration());
            } else if (request.actionType() == ActionType.DELETE) {
                workload.subtractDuration(year, month, request.trainingDuration());
            }

            log.debug(
                    "Updated workload for trainer '{}' ({}-{}): total duration now {} min",
                    username,
                    year,
                    month,
                    workload.getMonthlyDuration(year, month)
            );
            return workload;
        });
    }

    @Override
    public Optional<TrainerWorkload> findByUsername(String trainerUsername) {
        return Optional.ofNullable(storage.get(trainerUsername));
    }

    @Override
    public void clear() {
        storage.clear();
    }
}
