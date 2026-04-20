package com.hydro.api.controller;

import com.hydro.api.dto.RagAskRequest;
import com.hydro.api.dto.RagAskResponse;
import com.hydro.api.dto.RagIngestRequest;
import com.hydro.api.dto.RagIngestResponse;
import com.hydro.api.service.RagService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/rag")
public class RagController {

    private final RagService ragService;

    public RagController(RagService ragService) {
        this.ragService = ragService;
    }

    @PostMapping("/ingest")
    public RagIngestResponse ingest(@Valid @RequestBody RagIngestRequest request) {
        int ingested = ragService.ingest(request);
        return new RagIngestResponse(ingested);
    }

    @PostMapping("/ask")
    public RagAskResponse ask(@Valid @RequestBody RagAskRequest request) {
        return ragService.ask(request);
    }
}
