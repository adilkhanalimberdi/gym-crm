package com.epam.gymcrm.workload;

import com.epam.gymcrm.model.Trainer;
import com.epam.gymcrm.model.Training;

import java.time.LocalDate;

public record TrainerWorkloadRequest(
        String trainerUsername,
        String trainerFirstName,
        String trainerLastName,
        Boolean isActive,
        LocalDate trainingDate,
        Integer trainingDuration,
        WorkloadActionType actionType
) {

    public static TrainerWorkloadRequest forAdd(Trainer trainer, Training training) {
        return new TrainerWorkloadRequest(
                trainer.getUser().getUsername(),
                trainer.getUser().getFirstName(),
                trainer.getUser().getLastName(),
                trainer.getUser().isActive(),
                training.getTrainingDate(),
                training.getDuration(),
                WorkloadActionType.ADD
        );
    }

    public static TrainerWorkloadRequest forDelete(Training training, boolean trainerActive) {
        return new TrainerWorkloadRequest(
                training.getTrainer().username(),
                training.getTrainer().firstName(),
                training.getTrainer().lastName(),
                trainerActive,
                training.getTrainingDate(),
                training.getDuration(),
                WorkloadActionType.DELETE
        );
    }
}
