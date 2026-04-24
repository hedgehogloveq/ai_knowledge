package com.hydro.api.dto.eval;

import java.util.List;

public class RagOfflineEvalResponse {

    private final RagEvalSummary summary;
    private final List<RagEvalCaseResult> cases;

    public RagOfflineEvalResponse(RagEvalSummary summary, List<RagEvalCaseResult> cases) {
        this.summary = summary;
        this.cases = cases;
    }

    public RagEvalSummary getSummary() {
        return summary;
    }

    public List<RagEvalCaseResult> getCases() {
        return cases;
    }
}
