package com.epam.workload.web.error;

public class TrainerWorkloadNotFoundException extends RuntimeException {

    public TrainerWorkloadNotFoundException(String trainerUsername) {
        super("Trainer workload not found for username: " + trainerUsername);
    }
}
