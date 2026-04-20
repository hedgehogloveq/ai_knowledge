package com.hydro.api.dto;

public class RagIngestResponse {

    private final int ingested;

    public RagIngestResponse(int ingested) {
        this.ingested = ingested;
    }

    public int getIngested() {
        return ingested;
    }
}
