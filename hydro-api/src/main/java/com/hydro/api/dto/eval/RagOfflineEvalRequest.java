package com.hydro.api.dto.eval;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public class RagOfflineEvalRequest {

    @NotEmpty
    @Valid
    private List<RagEvalCaseRequest> cases;

    public List<RagEvalCaseRequest> getCases() {
        return cases;
    }

    public void setCases(List<RagEvalCaseRequest> cases) {
        this.cases = cases;
    }
}
