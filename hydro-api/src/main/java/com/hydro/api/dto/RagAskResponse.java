package com.hydro.api.dto;

import java.util.List;

public class RagAskResponse {

    private final String answer;
    private final List<RagSource> sources;

    public RagAskResponse(String answer, List<RagSource> sources) {
        this.answer = answer;
        this.sources = sources;
    }

    public String getAnswer() {
        return answer;
    }

    public List<RagSource> getSources() {
        return sources;
    }
}
