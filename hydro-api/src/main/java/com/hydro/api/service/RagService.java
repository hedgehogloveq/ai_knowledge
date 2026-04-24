package com.hydro.api.service;

import com.hydro.api.dto.RagAskRequest;
import com.hydro.api.dto.RagAskResponse;
import com.hydro.api.dto.RagDocumentItem;
import com.hydro.api.dto.RagIngestRequest;
import com.hydro.api.dto.RagSource;
import com.hydro.api.service.citation.CitationPostProcessor;
import com.hydro.api.service.citation.CitationValidator;
import com.hydro.api.service.etl.PolicyClauseParser;
import com.hydro.api.service.etl.RagChunkingEtlPipeline;
import com.hydro.api.service.query.QueryRewriteService;
import com.hydro.api.service.retrieval.HybridRetrievalHit;
import com.hydro.api.service.retrieval.HybridRetrievalService;
import com.hydro.api.service.routing.RoutingPolicy;
import com.hydro.api.service.routing.SpecialtyRoutingService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

@Service
public class RagService {

    private final VectorStore vectorStore;
    private final ChatClient.Builder chatClientBuilder;
    private final RagChunkingEtlPipeline ragChunkingEtlPipeline;
    private final HybridRetrievalService hybridRetrievalService;
    private final SpecialtyRoutingService specialtyRoutingService;
    private final CitationPostProcessor citationPostProcessor;
    private final CitationValidator citationValidator;
    private final PolicyClauseParser policyClauseParser;
    private final QueryRewriteService queryRewriteService;
    private final int embeddingBatchSize;

    public RagService(VectorStore vectorStore,
                      ChatClient.Builder chatClientBuilder,
                      RagChunkingEtlPipeline ragChunkingEtlPipeline,
                      HybridRetrievalService hybridRetrievalService,
                      SpecialtyRoutingService specialtyRoutingService,
                      CitationPostProcessor citationPostProcessor,
                      CitationValidator citationValidator,
                      PolicyClauseParser policyClauseParser,
                      QueryRewriteService queryRewriteService,
                      @Value("${hydro.rag.embedding.batch-size:10}") int embeddingBatchSize) {
        this.vectorStore = vectorStore;
        this.chatClientBuilder = chatClientBuilder;
        this.ragChunkingEtlPipeline = ragChunkingEtlPipeline;
        this.hybridRetrievalService = hybridRetrievalService;
        this.specialtyRoutingService = specialtyRoutingService;
        this.citationPostProcessor = citationPostProcessor;
        this.citationValidator = citationValidator;
        this.policyClauseParser = policyClauseParser;
        this.queryRewriteService = queryRewriteService;
        this.embeddingBatchSize = Math.max(1, embeddingBatchSize);
    }

    public int ingest(RagIngestRequest request) {
        List<Document> docs = new ArrayList<>();
        String ingestedAt = Instant.now().toString();
        for (RagDocumentItem item : request.getDocuments()) {
            PolicyClauseParser.ParsedAnchor parsedAnchor = policyClauseParser.parse(item.getTitle(), item.getContent());
            // 用户显式传值优先；缺失时回退到自动解析，保证 metadata 具备可追溯锚点。
            Integer resolvedPageNo = item.getPageNo() != null ? item.getPageNo() : parsedAnchor.pageNo();
            String resolvedClauseAnchor = hasText(item.getClauseAnchor()) ? item.getClauseAnchor() : parsedAnchor.clauseAnchor();

            List<RagChunkingEtlPipeline.Chunk> chunks = ragChunkingEtlPipeline.chunk(item);
            for (RagChunkingEtlPipeline.Chunk chunk : chunks) {
                // 每个 chunk 单独解析锚点：优先 chunk 内目录/条款，再回退文档级锚点。
                PolicyClauseParser.ParsedAnchor chunkAnchor = policyClauseParser.parseChunk(
                        chunk.text(),
                        resolvedClauseAnchor,
                        resolvedPageNo
                );
                Integer resolvedChunkPageNo = item.getPageNo() != null ? item.getPageNo() : chunkAnchor.pageNo();
                String resolvedChunkClauseAnchor = hasText(item.getClauseAnchor())
                        ? item.getClauseAnchor()
                        : chunkAnchor.clauseAnchor();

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
                if (resolvedChunkPageNo != null) {
                    metadata.put("pageNo", resolvedChunkPageNo);
                }
                if (hasText(resolvedChunkClauseAnchor)) {
                    metadata.put("clauseAnchor", resolvedChunkClauseAnchor);
                }
                docs.add(new Document(chunk.text(), metadata));
            }
        }

        if (!docs.isEmpty()) {
            addToVectorStoreInBatches(docs);
        }
        return docs.size();
    }

    private void addToVectorStoreInBatches(List<Document> docs) {
        // 某些 embedding 服务商单次输入条数有限制（例如 <=10），这里统一按批写入规避 400。
        for (int start = 0; start < docs.size(); start += embeddingBatchSize) {
            int end = Math.min(start + embeddingBatchSize, docs.size());
            vectorStore.add(docs.subList(start, end));
        }
    }

    public RagAskResponse ask(RagAskRequest request) {
        AskExecutionContext execution = prepareAskExecution(request);
        List<HybridRetrievalHit> hits = execution.hits();

        if (hits.isEmpty()) {
            return new RagAskResponse(
                    "未检索到可用知识片段，无法给出有依据的结论。请先调用 /api/v1/rag/ingest 导入资料。",
                    Collections.emptyList()
            );
        }

        String context = buildContext(hits);

        String systemPrompt = execution.routingPolicy().systemPrompt()
                + "输出时请在结论后使用 [编号] 标注来源。";
        String userPrompt = "问题：\n" + request.getQuestion() + "\n\n"
                + "检索查询：\n" + execution.retrievalQuery() + "\n\n"
                + "知识库片段：\n" + context + "\n\n"
                + "请输出：1) 结论 2) 关键依据 3) 风险与不确定性";

        String answer = callLlm(systemPrompt, userPrompt);

        // 核心质量门禁：严格校验模型输出的引用编号，确保都在[1..命中数]范围内。
        CitationValidator.ValidationResult validation = citationValidator.validate(answer, hits.size(), true);
        if (!validation.valid()) {
            String retryPrompt = userPrompt + "\n\n"
                    + "上一次回答引用不合规，原因：" + validation.reason() + "。\n"
                    + "请你重写，并且只能使用 [1-" + hits.size() + "] 的引用编号。";
            answer = callLlm(systemPrompt, retryPrompt);
            validation = citationValidator.validate(answer, hits.size(), true);
        }

        // 若二次生成仍不合规，则回退到系统可控模板，保证输出一定可引用。
        if (!validation.valid()) {
            answer = buildSafeFallbackAnswer(request.getQuestion(), hits);
        }

        String finalAnswer = citationPostProcessor.enforceExactAnchors(answer, hits);
        return new RagAskResponse(finalAnswer, toSources(hits));
    }

    public RagAskResponse askStream(RagAskRequest request, Consumer<String> deltaConsumer) {
        AskExecutionContext execution = prepareAskExecution(request);
        List<HybridRetrievalHit> hits = execution.hits();

        if (hits.isEmpty()) {
            String message = "未检索到可用知识片段，无法给出有依据的结论。请先调用 /api/v1/rag/ingest 导入资料。";
            deltaConsumer.accept(message);
            return new RagAskResponse(message, Collections.emptyList());
        }

        String context = buildContext(hits);
        String systemPrompt = execution.routingPolicy().systemPrompt()
                + "输出时请在结论后使用 [编号] 标注来源。";
        String userPrompt = "问题：\n" + request.getQuestion() + "\n\n"
                + "检索查询：\n" + execution.retrievalQuery() + "\n\n"
                + "知识库片段：\n" + context + "\n\n"
                + "请输出：1) 结论 2) 关键依据 3) 风险与不确定性";

        StringBuilder answerBuilder = new StringBuilder();
        // 流式路径优先保证“边生成边返回”，不做二次重写回放，最终完整结果在 done 事件给出。
        Iterable<String> chunks = chatClientBuilder.build()
                .prompt()
                .system(systemPrompt)
                .user(userPrompt)
                .stream()
                .content()
                .toIterable();

        for (String chunk : chunks) {
            if (!hasText(chunk)) {
                continue;
            }
            answerBuilder.append(chunk);
            deltaConsumer.accept(chunk);
        }

        String answer = answerBuilder.toString();
        if (!hasText(answer)) {
            answer = "模型未返回内容，请重试或检查模型配置。";
        }

        return new RagAskResponse(answer, toSources(hits));
    }

    private AskExecutionContext prepareAskExecution(RagAskRequest request) {
        RoutingPolicy routingPolicy = specialtyRoutingService.resolve(request.getSpecialty());
        QueryRewriteService.RewriteResult rewriteResult = queryRewriteService
                .rewriteForRetrieval(request.getQuestion(), routingPolicy.specialty());

        List<HybridRetrievalHit> hits = hybridRetrievalService.retrieve(
                rewriteResult.query(),
                request.getTopK(),
                routingPolicy
        );

        // 若重写后命中为空，回退原问题再检索，保证稳定性优先。
        if (hits.isEmpty() && rewriteResult.rewritten()) {
            hits = hybridRetrievalService.retrieve(
                    request.getQuestion(),
                    request.getTopK(),
                    routingPolicy
            );
        }
        return new AskExecutionContext(routingPolicy, rewriteResult.query(), hits);
    }

    // 将检索结果转换为对模型友好的上下文块，并显式带入锚点信息。
    private String buildContext(List<HybridRetrievalHit> hits) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < hits.size(); i++) {
            HybridRetrievalHit hit = hits.get(i);
            builder.append("[")
                    .append(i + 1)
                    .append("]\n")
                    .append(hit.getContent())
                    .append("\n")
                    .append("anchor=")
                    .append(hit.getAnchor())
                    .append("\n\n");
        }
        return builder.toString().trim();
    }

    private List<RagSource> toSources(List<HybridRetrievalHit> hits) {
        List<RagSource> sources = new ArrayList<>(hits.size());
        for (HybridRetrievalHit hit : hits) {
            sources.add(new RagSource(
                    trim(hit.getContent(), 300),
                    hit.getMetadata(),
                    hit.getAnchor(),
                    hit.getScore()
            ));
        }
        return sources;
    }

    private String callLlm(String systemPrompt, String userPrompt) {
        return chatClientBuilder.build()
                .prompt()
                .system(systemPrompt)
                .user(userPrompt)
                .call()
                .content();
    }

    private String buildSafeFallbackAnswer(String question, List<HybridRetrievalHit> hits) {
        StringBuilder builder = new StringBuilder();
        builder.append("结论：基于当前检索证据，问题“")
                .append(question)
                .append("”可参考以下依据；最终结论建议人工复核。\n\n");
        builder.append("关键依据：\n");

        int limit = Math.min(3, hits.size());
        for (int i = 0; i < limit; i++) {
            HybridRetrievalHit hit = hits.get(i);
            builder.append("[")
                    .append(i + 1)
                    .append("] ")
                    .append(trim(hit.getContent(), 180))
                    .append("\n");
        }

        builder.append("\n风险与不确定性：当前回答由回退模板生成，建议核对条款原文与页码锚点。");
        return builder.toString();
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

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private record AskExecutionContext(
            RoutingPolicy routingPolicy,
            String retrievalQuery,
            List<HybridRetrievalHit> hits
    ) {
    }
}
