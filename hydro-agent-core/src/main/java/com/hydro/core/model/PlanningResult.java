package com.hydro.core.model;

import com.hydro.spi.OutputSchema;
import com.hydro.spi.RuleSpec;
import com.hydro.spi.ToolSpec;

import java.util.List;

public class PlanningResult {
    private final String specialty;
    private final String taskSummary;
    private final List<ToolSpec> selectedTools;
    private final List<RuleSpec> selectedRules;
    private final OutputSchema outputSchema;
    private final List<String> nextActions;

    public PlanningResult(String specialty, String taskSummary, List<ToolSpec> selectedTools, List<RuleSpec> selectedRules,
                          OutputSchema outputSchema, List<String> nextActions) {
        this.specialty = specialty;
        this.taskSummary = taskSummary;
        this.selectedTools = selectedTools;
        this.selectedRules = selectedRules;
        this.outputSchema = outputSchema;
        this.nextActions = nextActions;
    }

    public String specialty() {
        return specialty;
    }

    public String taskSummary() {
        return taskSummary;
    }

    public List<ToolSpec> selectedTools() {
        return selectedTools;
    }

    public List<RuleSpec> selectedRules() {
        return selectedRules;
    }

    public OutputSchema outputSchema() {
        return outputSchema;
    }

    public List<String> nextActions() {
        return nextActions;
    }
}
