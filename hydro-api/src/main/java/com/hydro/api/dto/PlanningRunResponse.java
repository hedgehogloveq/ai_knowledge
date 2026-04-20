package com.hydro.api.dto;

import com.hydro.spi.OutputSchema;
import com.hydro.spi.RuleSpec;
import com.hydro.spi.ToolSpec;

import java.util.List;

public class PlanningRunResponse {
    private final String specialty;
    private final String summary;
    private final List<ToolSpec> tools;
    private final List<RuleSpec> rules;
    private final OutputSchema outputSchema;
    private final List<String> nextActions;

    public PlanningRunResponse(String specialty, String summary, List<ToolSpec> tools, List<RuleSpec> rules,
                               OutputSchema outputSchema, List<String> nextActions) {
        this.specialty = specialty;
        this.summary = summary;
        this.tools = tools;
        this.rules = rules;
        this.outputSchema = outputSchema;
        this.nextActions = nextActions;
    }

    public String getSpecialty() {
        return specialty;
    }

    public String getSummary() {
        return summary;
    }

    public List<ToolSpec> getTools() {
        return tools;
    }

    public List<RuleSpec> getRules() {
        return rules;
    }

    public OutputSchema getOutputSchema() {
        return outputSchema;
    }

    public List<String> getNextActions() {
        return nextActions;
    }
}
