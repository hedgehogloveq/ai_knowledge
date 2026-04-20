package com.hydro.core;

import com.hydro.core.model.PlanningRequest;
import com.hydro.core.model.PlanningResult;
import com.hydro.core.plugin.PluginRegistry;
import com.hydro.spi.SpecialtyPlugin;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

@Service
public class AgentOrchestrator {

    private final PluginRegistry pluginRegistry;

    public AgentOrchestrator(PluginRegistry pluginRegistry) {
        this.pluginRegistry = pluginRegistry;
    }

    public PlanningResult run(PlanningRequest request) {
        SpecialtyPlugin plugin = pluginRegistry.findByName(request.specialty())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Unknown specialty plugin: " + request.specialty() + ", available: " + pluginRegistry.listNames()));

        if (!plugin.supportedTasks().contains(request.taskType())) {
            throw new IllegalArgumentException(
                    "Task type " + request.taskType() + " is not supported by plugin " + plugin.name());
        }

        String summary = String.format(
                "Task accepted for specialty %s. Watershed=%s, planningYear=%s. " +
                        "Next step should run retrieval, tool execution, drafting and compliance checks.",
                request.specialty(),
                request.watershedCode(),
                request.planningYear()
        );

        return new PlanningResult(
                plugin.name(),
                summary,
                plugin.registerTools(),
                plugin.registerRules(),
                plugin.outputSchema(),
                Arrays.asList(
                        "Retrieve policy evidence with recency filter",
                        "Execute domain calculators for indicators",
                        "Draft structured output and collect citation anchors",
                        "Run compliance checks before human review gate"
                )
        );
    }
}
