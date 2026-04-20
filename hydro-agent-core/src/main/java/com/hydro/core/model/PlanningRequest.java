package com.hydro.core.model;

import com.hydro.spi.TaskType;

public class PlanningRequest {
    private final String specialty;
    private final TaskType taskType;
    private final String watershedCode;
    private final String planningYear;
    private final String userPrompt;

    public PlanningRequest(String specialty, TaskType taskType, String watershedCode, String planningYear, String userPrompt) {
        this.specialty = specialty;
        this.taskType = taskType;
        this.watershedCode = watershedCode;
        this.planningYear = planningYear;
        this.userPrompt = userPrompt;
    }

    public String specialty() {
        return specialty;
    }

    public TaskType taskType() {
        return taskType;
    }

    public String watershedCode() {
        return watershedCode;
    }

    public String planningYear() {
        return planningYear;
    }

    public String userPrompt() {
        return userPrompt;
    }
}
