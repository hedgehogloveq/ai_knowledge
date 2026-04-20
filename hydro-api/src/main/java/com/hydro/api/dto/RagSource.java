package com.hydro.api.dto;

import java.util.Map;

public class RagSource {

    private final String snippet;
    private final Map<String, Object> metadata;

    public RagSource(String snippet, Map<String, Object> metadata) {
        this.snippet = snippet;
        this.metadata = metadata;
    }

    public String getSnippet() {
        return snippet;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }
}
