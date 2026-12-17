package com.epam.workload.document;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "trainer_training_summaries")
@CompoundIndex(
        name = "idx_trainer_first_last_name",
        def = "{'trainerFirstName': 1, 'trainerLastName': 1}"
)
public class TrainerSummaryDocument {

    @Id
    private String trainerUsername;
    private String trainerFirstName;
    private String trainerLastName;
    private Boolean trainerStatus;

    @Builder.Default
    private List<YearRecord> years = new ArrayList<>();

    @Version
    private Long version;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class YearRecord {
        private int year;
        private List<MonthRecord> months = new ArrayList<>();
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MonthRecord {
        private int month;
        private int trainingSummaryDuration;
    }
}
