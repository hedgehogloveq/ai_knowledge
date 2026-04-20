package com.hydro.api.dto;

import com.hydro.spi.TaskType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class PlanningRunRequest {
    @NotBlank
    private String specialty;
    @NotNull
    private TaskType taskType;
    @NotBlank
    private String watershedCode;
    @NotBlank
    private String planningYear;
    @NotBlank
    private String prompt;

    public String getSpecialty() {
        return specialty;
    }

    public void setSpecialty(String specialty) {
        this.specialty = specialty;
    }

    public TaskType getTaskType() {
        return taskType;
    }

    public void setTaskType(TaskType taskType) {
        this.taskType = taskType;
    }

    public String getWatershedCode() {
        return watershedCode;
    }

    public void setWatershedCode(String watershedCode) {
        this.watershedCode = watershedCode;
    }

    public String getPlanningYear() {
        return planningYear;
    }

    public void setPlanningYear(String planningYear) {
        this.planningYear = planningYear;
    }

    public String getPrompt() {
        return prompt;
    }

    public void setPrompt(String prompt) {
        this.prompt = prompt;
    }
}
