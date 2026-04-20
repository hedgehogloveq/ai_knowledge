package com.hydro.api.controller;

import com.hydro.api.dto.PlanningRunRequest;
import com.hydro.api.dto.PlanningRunResponse;
import com.hydro.core.AgentOrchestrator;
import com.hydro.core.model.PlanningRequest;
import com.hydro.core.model.PlanningResult;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/planning")
public class PlanningController {

    private final AgentOrchestrator orchestrator;

    public PlanningController(AgentOrchestrator orchestrator) {
        this.orchestrator = orchestrator;
    }

    @PostMapping("/run")
    public PlanningRunResponse run(@Valid @RequestBody PlanningRunRequest request) {
        PlanningResult result = orchestrator.run(new PlanningRequest(
                request.getSpecialty(),
                request.getTaskType(),
                request.getWatershedCode(),
                request.getPlanningYear(),
                request.getPrompt()
        ));

        return new PlanningRunResponse(
                result.specialty(),
                result.taskSummary(),
                result.selectedTools(),
                result.selectedRules(),
                result.outputSchema(),
                result.nextActions()
        );
    }
}
