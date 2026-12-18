package com.epam.workload.repository;

import com.epam.workload.document.TrainerSummaryDocument;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TrainerSummaryMongoRepository extends MongoRepository<TrainerSummaryDocument, String> {

    Optional<TrainerSummaryDocument> findByTrainerUsername(String trainerUsername);

    List<TrainerSummaryDocument> findByTrainerFirstNameAndTrainerLastName(
            String trainerFirstName,
            String trainerLastName
    );
}
