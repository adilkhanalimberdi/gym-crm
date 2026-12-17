package com.epam.workload.model;

import lombok.Getter;
import lombok.Setter;

import java.util.Map;
import java.util.TreeMap;

@Getter
@Setter
public class TrainerWorkload {

    private final String trainerUsername;
    private String trainerFirstName;
    private String trainerLastName;
    private boolean trainerStatus;
    private final Map<Integer, Map<Integer, Integer>> yearlyWorkloads = new TreeMap<>();

    public TrainerWorkload(
            String trainerUsername,
            String trainerFirstName,
            String trainerLastName,
            boolean trainerStatus
    ) {
        this.trainerUsername = trainerUsername;
        this.trainerFirstName = trainerFirstName;
        this.trainerLastName = trainerLastName;
        this.trainerStatus = trainerStatus;
    }

    public void addDuration(int year, int month, int duration) {
        yearlyWorkloads
                .computeIfAbsent(year, ignored -> new TreeMap<>())
                .merge(month, duration, Integer::sum);
    }

    public void subtractDuration(int year, int month, int duration) {
        Map<Integer, Integer> months = yearlyWorkloads.get(year);
        if (months == null) {
            return;
        }
        Integer current = months.get(month);
        if (current == null) {
            return;
        }
        int updated = Math.max(0, current - duration);
        if (updated == 0) {
            months.remove(month);
            if (months.isEmpty()) {
                yearlyWorkloads.remove(year);
            }
        } else {
            months.put(month, updated);
        }
    }

    public int getMonthlyDuration(int year, int month) {
        Map<Integer, Integer> months = yearlyWorkloads.get(year);
        if (months == null) {
            return 0;
        }
        return months.getOrDefault(month, 0);
    }
}
