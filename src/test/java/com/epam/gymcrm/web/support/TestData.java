package com.epam.gymcrm.web.support;

import com.epam.gymcrm.model.Trainee;
import com.epam.gymcrm.model.Trainer;
import com.epam.gymcrm.model.Training;
import com.epam.gymcrm.model.TrainingType;
import com.epam.gymcrm.model.User;

import java.time.LocalDate;

/** Builders shared by the REST tests. */
public final class TestData {

    public static final String JOHN = "John.Smith";
    public static final String ANNA = "Anna.Lee";
    public static final String SAMPLE_TOKEN = "sample.jwt.token";

    private TestData() {
    }

    public static String bearer(String token) {
        return "Bearer " + token;
    }

    public static TrainingType yoga() {
        return new TrainingType(2L, "Yoga");
    }

    public static Trainee trainee() {
        return new Trainee(
                new User("John", "Smith", JOHN, "$2a$10$hashedPassword"),
                LocalDate.of(1992, 7, 20),
                "7 River Road"
        );
    }

    public static Trainer trainer() {
        return new Trainer(new User("Anna", "Lee", ANNA, "$2a$10$hashedPassword"), yoga());
    }

    public static Training training(Trainee trainee, Trainer trainer) {
        return new Training(
                trainee.toParticipant(),
                trainer.toParticipant(),
                "Morning Yoga",
                trainer.getSpecialization(),
                LocalDate.of(2026, 11, 2),
                60
        );
    }
}
