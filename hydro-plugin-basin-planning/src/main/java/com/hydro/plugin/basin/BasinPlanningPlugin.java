package com.hydro.plugin.basin;

import com.hydro.spi.OutputField;
import com.hydro.spi.OutputSchema;
import com.hydro.spi.PromptTemplate;
import com.hydro.spi.RuleSpec;
import com.hydro.spi.SpecialtyPlugin;
import com.hydro.spi.TaskType;
import com.hydro.spi.ToolSpec;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class BasinPlanningPlugin implements SpecialtyPlugin {

    @Override
    public String name() {
        return "basin-planning";
    }

    @Override
    public Set<TaskType> supportedTasks() {
        return new LinkedHashSet<>(Arrays.asList(
                TaskType.DIAGNOSIS,
                TaskType.OBJECTIVE_DESIGN,
                TaskType.SCHEME_COMPARISON,
                TaskType.TEXT_DRAFTING
        ));
    }

    @Override
    public List<ToolSpec> registerTools() {
        return Arrays.asList(
                new ToolSpec("demand-forecast", "Demand Forecast", "Estimate regional water demand under scenarios",
                        Arrays.asList("watershedCode", "planningYear", "industryProfile")),
                new ToolSpec("eco-flow-check", "Ecological Flow Check", "Validate ecological flow constraints by section",
                        Arrays.asList("sectionId", "monthlyRunoffSeries")),
                new ToolSpec("allocation-balance", "Allocation Balance", "Compute supply-demand balance with reliability targets",
                        Arrays.asList("supplySources", "demandSeries", "reliabilityTarget"))
        );
    }

    @Override
    public List<RuleSpec> registerRules() {
        return Arrays.asList(
                new RuleSpec("R-BP-001", "Conclusions must reference effective policy clauses", "regulation", "high"),
                new RuleSpec("R-BP-002", "Indicator units and temporal granularity must be consistent", "methodology", "high"),
                new RuleSpec("R-BP-003", "Scheme comparison must include uncertainty notes", "quality", "medium")
        );
    }

    @Override
    public OutputSchema outputSchema() {
        return new OutputSchema(
                "basin_planning_result_v1",
                Arrays.asList(
                        new OutputField("planning_background", "string", true, "Current watershed status and core issues"),
                        new OutputField("targets_and_indicators", "array", true, "Targets with quantitative indicators"),
                        new OutputField("candidate_schemes", "array", true, "Alternative schemes and tradeoffs"),
                        new OutputField("recommended_scheme", "object", true, "Preferred scheme with reasons"),
                        new OutputField("citations", "array", true, "Evidence references with source anchors"),
                        new OutputField("uncertainty_notes", "array", false, "Known uncertainties and assumptions")
                )
        );
    }

    @Override
    public List<PromptTemplate> promptTemplates() {
        return Arrays.asList(
                new PromptTemplate(
                        "SCHEME_COMPARISON",
                        "You are a basin-planning assistant. " +
                                "Compare candidate schemes using reliability, ecology and cost constraints. " +
                                "Return JSON only based on output schema and include citations."
                )
        );
    }
}
