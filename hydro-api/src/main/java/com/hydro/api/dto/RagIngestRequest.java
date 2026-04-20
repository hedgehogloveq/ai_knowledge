package com.hydro.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public class RagIngestRequest {

    @NotEmpty
    @Valid
    private List<RagDocumentItem> documents;

    public List<RagDocumentItem> getDocuments() {
        return documents;
    }

    public void setDocuments(List<RagDocumentItem> documents) {
        this.documents = documents;
    }
}
