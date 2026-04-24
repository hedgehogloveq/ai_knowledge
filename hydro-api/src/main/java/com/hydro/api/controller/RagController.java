package com.hydro.api.controller;

import com.hydro.api.dto.RagAskRequest;
import com.hydro.api.dto.RagAskResponse;
import com.hydro.api.dto.RagFileIngestSubmitResponse;
import com.hydro.api.dto.RagFileIngestTaskStatusResponse;
import com.hydro.api.dto.RagIngestRequest;
import com.hydro.api.dto.RagIngestResponse;
import com.hydro.api.dto.eval.RagOfflineEvalRequest;
import com.hydro.api.dto.eval.RagOfflineEvalResponse;
import com.hydro.api.service.RagService;
import com.hydro.api.service.eval.RagOfflineEvalService;
import com.hydro.api.service.file.RagFileIngestService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executor;

@RestController
@RequestMapping("/api/v1/rag")
public class RagController {

    private final RagService ragService;
    private final RagOfflineEvalService ragOfflineEvalService;
    private final RagFileIngestService ragFileIngestService;
    private final Executor ragAskStreamExecutor;

    public RagController(RagService ragService,
                         RagOfflineEvalService ragOfflineEvalService,
                         RagFileIngestService ragFileIngestService,
                         @Qualifier("ragAskStreamExecutor") Executor ragAskStreamExecutor) {
        this.ragService = ragService;
        this.ragOfflineEvalService = ragOfflineEvalService;
        this.ragFileIngestService = ragFileIngestService;
        this.ragAskStreamExecutor = ragAskStreamExecutor;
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

    @PostMapping(value = "/ask", params = "stream=true", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter askStream(@Valid @RequestBody RagAskRequest request) {
        SseEmitter emitter = new SseEmitter(0L);

        ragAskStreamExecutor.execute(() -> {
            try {
                RagAskResponse response = ragService.askStream(request, chunk -> sendEvent(emitter, "delta", Map.of("text", chunk)));
                Map<String, Object> done = new LinkedHashMap<>();
                done.put("answer", response.getAnswer());
                done.put("sources", response.getSources());
                sendEvent(emitter, "done", done);
                emitter.complete();
            } catch (Exception ex) {
                try {
                    sendEvent(emitter, "error", Map.of("message", ex.getMessage() == null ? "stream failed" : ex.getMessage()));
                    emitter.complete();
                } catch (Exception ignored) {
                    emitter.completeWithError(ex);
                }
            }
        });

        return emitter;
    }

    @PostMapping(value = "/ingest/file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public RagFileIngestSubmitResponse ingestFile(@RequestParam("file") MultipartFile file,
                                                  @RequestParam(value = "specialty", required = false) String specialty,
                                                  @RequestParam(value = "source", required = false) String source,
                                                  @RequestParam(value = "docId", required = false) String docId,
                                                  @RequestParam(value = "title", required = false) String title) {
        return ragFileIngestService.submit(file, specialty, source, docId, title);
    }

    @GetMapping("/ingest/file/tasks/{taskId}")
    public RagFileIngestTaskStatusResponse getFileTaskStatus(@PathVariable("taskId") String taskId) {
        return ragFileIngestService.getTaskStatus(taskId);
    }

    @PostMapping("/eval/offline")
    public RagOfflineEvalResponse offlineEval(@Valid @RequestBody RagOfflineEvalRequest request) {
        return ragOfflineEvalService.evaluate(request);
    }

    private void sendEvent(SseEmitter emitter, String eventName, Object payload) {
        try {
            emitter.send(SseEmitter.event().name(eventName).data(payload));
        } catch (IOException ex) {
            throw new IllegalStateException("SSE send failed", ex);
        }
    }
}
