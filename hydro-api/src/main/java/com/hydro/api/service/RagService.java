package com.hydro.api.service;

import com.hydro.api.dto.RagAskRequest;
import com.hydro.api.dto.RagAskResponse;
import com.hydro.api.dto.RagDocumentItem;
import com.hydro.api.dto.RagIngestRequest;
import com.hydro.api.dto.RagSource;
import com.hydro.api.service.etl.RagChunkingEtlPipeline;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class RagService {

    private final VectorStore vectorStore;
    private final ChatClient.Builder chatClientBuilder;
    private final RagChunkingEtlPipeline ragChunkingEtlPipeline;

    public RagService(VectorStore vectorStore,
                      ChatClient.Builder chatClientBuilder,
                      RagChunkingEtlPipeline ragChunkingEtlPipeline) {
        this.vectorStore = vectorStore;
        this.chatClientBuilder = chatClientBuilder;
        this.ragChunkingEtlPipeline = ragChunkingEtlPipeline;
    }

    public int ingest(RagIngestRequest request) {
        List<Document> docs = new ArrayList<>();
        String ingestedAt = Instant.now().toString();
        for (RagDocumentItem item : request.getDocuments()) {
            List<RagChunkingEtlPipeline.Chunk> chunks = ragChunkingEtlPipeline.chunk(item);
            for (RagChunkingEtlPipeline.Chunk chunk : chunks) {
                Map<String, Object> metadata = new LinkedHashMap<>();
                metadata.put("docId", item.getDocId());
                metadata.put("title", item.getTitle());
                metadata.put("source", item.getSource());
                metadata.put("specialty", item.getSpecialty());
                metadata.put("ingestedAt", ingestedAt);
                metadata.put("chunkId", chunk.chunkId());
                metadata.put("chunkIndex", chunk.index());
                metadata.put("chunkCount", chunk.total());
                metadata.put("startOffset", chunk.startOffset());
                metadata.put("endOffset", chunk.endOffset());
                docs.add(new Document(chunk.text(), metadata));
            }
        }

        if (!docs.isEmpty()) {
            vectorStore.add(docs);
        }
        return docs.size();
    }

    public RagAskResponse ask(RagAskRequest request) {
        SearchRequest searchRequest = SearchRequest.builder()
                .query(request.getQuestion())
                .topK(request.getTopK())
                .build();

        List<Document> hits = vectorStore.similaritySearch(searchRequest);
        if (hits == null) {
            hits = Collections.emptyList();
        }

        if (hits.isEmpty()) {
            return new RagAskResponse(
                    "未检索到可用知识片段，无法给出有依据的结论。请先调用 /api/v1/rag/ingest 导入资料。",
                    Collections.emptyList()
            );
        }

        StringBuilder context = new StringBuilder();
        List<RagSource> sources = new ArrayList<>();
        for (int i = 0; i < hits.size(); i++) {
            Document doc = hits.get(i);
            String text = doc.getText();
            Map<String, Object> metadata = doc.getMetadata();

            context.append("[").append(i + 1).append("]\n");
            context.append(text).append("\n");
            context.append("meta=").append(metadata).append("\n\n");

            sources.add(new RagSource(trim(text, 300), metadata));
        }

        String systemPrompt = "你是水利流域规划助手。必须仅基于给定知识库片段回答，结论后用 [编号] 形式标注依据。"
                + "如果证据不足，明确写出“证据不足”。";
        String userPrompt = "问题：\n" + request.getQuestion() + "\n\n"
                + "知识库片段：\n" + context + "\n"
                + "请输出：1) 结论 2) 关键依据 3) 风险与不确定性";

        String answer = chatClientBuilder.build()
                .prompt()
                .system(systemPrompt)
                .user(userPrompt)
                .call()
                .content();

        return new RagAskResponse(answer, sources);
    }

    private String trim(String input, int maxLen) {
        if (input == null) {
            return "";
        }
        if (input.length() <= maxLen) {
            return input;
        }
        return input.substring(0, maxLen) + "...";
    }
}
