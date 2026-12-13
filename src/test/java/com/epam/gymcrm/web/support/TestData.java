package com.epam.gymcrm.web.support;

import com.epam.gymcrm.model.Trainee;
import com.epam.gymcrm.model.Trainer;
import com.epam.gymcrm.model.Training;
import com.epam.gymcrm.model.TrainingType;
import com.epam.gymcrm.model.User;
import org.springframework.http.HttpHeaders;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Base64;

/** Builders shared by the REST tests. */
public final class TestData {

    public static final String JOHN = "John.Smith";
    public static final String ANNA = "Anna.Lee";

    private TestData() {
    }

    public static String basic(String username, String password) {
        String pair = username + ":" + password;
        return "Basic " + Base64.getEncoder().encodeToString(pair.getBytes(StandardCharsets.UTF_8));
    }

    public static HttpHeaders johnAuth() {
        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.AUTHORIZATION, basic(JOHN, "secret"));
        return headers;
    }

    public static TrainingType yoga() {
        return new TrainingType(2L, "Yoga");
    }

    public static Trainee trainee() {
        return new Trainee(
                new User("John", "Smith", JOHN, "secret"),
                LocalDate.of(1992, 7, 20),
                "7 River Road"
        );
    }

    public static Trainer trainer() {
        return new Trainer(new User("Anna", "Lee", ANNA, "pw"), yoga());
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
