package com.epam.workload.repository;

import com.epam.workload.dto.TrainerWorkloadRequest;
import com.epam.workload.model.TrainerWorkload;

import java.util.List;
import java.util.Optional;

public interface TrainerWorkloadRepository {

    TrainerWorkload applyUpdate(TrainerWorkloadRequest request);

    Optional<TrainerWorkload> findByUsername(String trainerUsername);

    List<TrainerWorkload> findByFirstNameAndLastName(String firstName, String lastName);

    void clear();
}
