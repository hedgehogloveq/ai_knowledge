package com.hydro.api.service.file;

import com.hydro.api.dto.RagDocumentItem;
import com.hydro.api.dto.RagIngestRequest;
import com.hydro.api.service.RagService;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class RagFileIngestAsyncProcessor {

    private final RagService ragService;
    private final DocumentTextExtractor documentTextExtractor;

    public RagFileIngestAsyncProcessor(RagService ragService, DocumentTextExtractor documentTextExtractor) {
        this.ragService = ragService;
        this.documentTextExtractor = documentTextExtractor;
    }

    @Async("ragFileIngestExecutor")
    public void process(FileIngestTask task, byte[] fileBytes, String title) {
        task.markRunning();
        try {
            String content = documentTextExtractor.extractText(fileBytes, task.getFileName());
            if (content == null || content.isBlank()) {
                task.markFailed("文件解析结果为空，无法入库。");
                return;
            }

            RagDocumentItem item = new RagDocumentItem();
            item.setDocId(task.getDocId());
            item.setTitle(title);
            item.setSource(task.getSource());
            item.setSpecialty(task.getSpecialty());
            item.setContent(content);

            RagIngestRequest request = new RagIngestRequest();
            request.setDocuments(List.of(item));

            // 异步任务内直接复用现有 JSON 入库链路，保证 chunk/metadata 规则一致。
            int ingested = ragService.ingest(request);
            if (ingested <= 0) {
                task.markFailed("文本可读但未生成有效分片，请检查文档内容。");
                return;
            }
            task.markSuccess(ingested);
        } catch (Exception ex) {
            task.markFailed("入库失败: " + rootMessage(ex));
        }
    }

    private String rootMessage(Throwable throwable) {
        Throwable cursor = throwable;
        while (cursor.getCause() != null) {
            cursor = cursor.getCause();
        }
        String message = cursor.getMessage();
        return (message == null || message.isBlank()) ? cursor.getClass().getSimpleName() : message;
    }
}
