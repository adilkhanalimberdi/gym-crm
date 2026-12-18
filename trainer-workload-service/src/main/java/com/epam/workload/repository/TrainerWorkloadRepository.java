package com.epam.workload.repository;

import com.epam.workload.dto.TrainerWorkloadRequest;
import com.epam.workload.model.TrainerWorkload;

import java.util.Optional;

public interface TrainerWorkloadRepository {

    TrainerWorkload applyUpdate(TrainerWorkloadRequest request);

    Optional<TrainerWorkload> findByUsername(String trainerUsername);

    void clear();
}
