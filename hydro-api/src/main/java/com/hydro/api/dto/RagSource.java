package com.hydro.api.dto;

import java.util.Map;

public class RagSource {

    private final String snippet;
    private final Map<String, Object> metadata;
    private final String anchor;
    private final Double score;

    public RagSource(String snippet, Map<String, Object> metadata, String anchor, Double score) {
        this.snippet = snippet;
        this.metadata = metadata;
        this.anchor = anchor;
        this.score = score;
    }

    public String getSnippet() {
        return snippet;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }

    public String getAnchor() {
        return anchor;
    }

    public Double getScore() {
        return score;
    }
}
