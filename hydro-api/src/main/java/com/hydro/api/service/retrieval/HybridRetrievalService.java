package com.hydro.api.service.retrieval;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hydro.api.service.routing.RoutingPolicy;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

@Service
public class HybridRetrievalService {

    private static final int RRF_K = 60;
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final VectorStore vectorStore;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public HybridRetrievalService(VectorStore vectorStore, JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.vectorStore = vectorStore;
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    public List<HybridRetrievalHit> retrieve(String question, int topK, RoutingPolicy routingPolicy) {
        int candidateSize = Math.max(topK * 2, 8);
        Map<String, Candidate> merged = new LinkedHashMap<>();

        // 第一阶段：向量检索，保障语义召回能力。
        List<Document> vectorDocs = vectorSearch(question, candidateSize);
        mergeVectorResults(vectorDocs, merged, routingPolicy);

        // 第二阶段：词法检索（BM25/FTS），补齐法规术语类关键词命中。
        List<Candidate> lexicalCandidates = lexicalSearch(question, candidateSize, routingPolicy.specialty());
        mergeLexicalResults(lexicalCandidates, merged, routingPolicy);

        // 采用 RRF（Reciprocal Rank Fusion）融合向量与词法检索排名，增强召回稳定性。
        List<Candidate> ranked = new ArrayList<>(merged.values());
        for (Candidate candidate : ranked) {
            double score = 0D;
            if (candidate.vectorRank > 0) {
                score += 1D / (RRF_K + candidate.vectorRank);
            }
            if (candidate.lexicalRank > 0) {
                score += 1D / (RRF_K + candidate.lexicalRank);
            }
            candidate.score = score;
        }
        ranked.sort(Comparator.comparingDouble((Candidate c) -> c.score).reversed());

        List<HybridRetrievalHit> hits = new ArrayList<>();
        int limit = Math.min(topK, ranked.size());
        for (int i = 0; i < limit; i++) {
            Candidate c = ranked.get(i);
            hits.add(new HybridRetrievalHit(
                    c.content,
                    c.metadata,
                    buildAnchor(c.metadata),
                    c.score,
                    c.vectorRank,
                    c.lexicalRank
            ));
        }

        // 针对中文术语/短句问法，若混合检索仍为空，回退到专项内最近文档兜底检索。
        if (hits.isEmpty()) {
            List<Candidate> fallback = fallbackSearch(topK, routingPolicy.specialty());
            for (Candidate c : fallback) {
                hits.add(new HybridRetrievalHit(
                        c.content,
                        c.metadata,
                        buildAnchor(c.metadata),
                        0.0001D,
                        0,
                        0
                ));
            }
        }
        return hits;
    }

    private List<Document> vectorSearch(String question, int topK) {
        SearchRequest request = SearchRequest.builder().query(question).topK(topK).build();
        List<Document> docs = vectorStore.similaritySearch(request);
        return docs == null ? Collections.emptyList() : docs;
    }

    private void mergeVectorResults(List<Document> vectorDocs, Map<String, Candidate> merged, RoutingPolicy policy) {
        int rank = 0;
        for (Document doc : vectorDocs) {
            Map<String, Object> metadata = safeMetadata(doc.getMetadata());
            if (!acceptByPolicy(metadata, policy)) {
                continue;
            }
            rank++;
            String key = buildDedupKey(doc.getText(), metadata);
            Candidate candidate = merged.computeIfAbsent(key, ignored -> new Candidate(doc.getText(), metadata));
            if (candidate.vectorRank == 0) {
                candidate.vectorRank = rank;
            }
        }
    }

    private List<Candidate> lexicalSearch(String question, int topK, String specialty) {
        String sql = """
                SELECT
                    content,
                    metadata::text AS metadata_json,
                    ts_rank_cd(
                        to_tsvector('simple', content),
                        websearch_to_tsquery('simple', ?)
                    ) AS lexical_score
                FROM vector_store
                WHERE to_tsvector('simple', content) @@ websearch_to_tsquery('simple', ?)
                  AND (? = 'default' OR metadata::jsonb ->> 'specialty' = ?)
                ORDER BY lexical_score DESC
                LIMIT ?
                """;

        return jdbcTemplate.query(sql, rs -> {
            List<Candidate> out = new ArrayList<>();
            while (rs.next()) {
                String content = rs.getString("content");
                String metadataJson = rs.getString("metadata_json");
                Map<String, Object> metadata = parseMetadata(metadataJson);
                out.add(new Candidate(content, metadata));
            }
            return out;
        }, question, question, specialty, specialty, topK);
    }

    private void mergeLexicalResults(List<Candidate> lexicalCandidates, Map<String, Candidate> merged, RoutingPolicy policy) {
        int rank = 0;
        for (Candidate row : lexicalCandidates) {
            if (!acceptByPolicy(row.metadata, policy)) {
                continue;
            }
            rank++;
            String key = buildDedupKey(row.content, row.metadata);
            Candidate candidate = merged.computeIfAbsent(key, ignored -> new Candidate(row.content, row.metadata));
            if (candidate.lexicalRank == 0) {
                candidate.lexicalRank = rank;
            }
        }
    }

    private List<Candidate> fallbackSearch(int topK, String specialty) {
        String sql = """
                SELECT content, metadata::text AS metadata_json
                FROM vector_store
                WHERE (? = 'default' OR metadata::jsonb ->> 'specialty' = ?)
                ORDER BY COALESCE(metadata::jsonb ->> 'ingestedAt', '') DESC
                LIMIT ?
                """;

        return jdbcTemplate.query(sql, rs -> {
            List<Candidate> out = new ArrayList<>();
            while (rs.next()) {
                String content = rs.getString("content");
                String metadataJson = rs.getString("metadata_json");
                Map<String, Object> metadata = parseMetadata(metadataJson);
                out.add(new Candidate(content, metadata));
            }
            return out;
        }, specialty, specialty, topK);
    }

    private Map<String, Object> safeMetadata(Map<String, Object> metadata) {
        return metadata == null ? Collections.emptyMap() : metadata;
    }

    private Map<String, Object> parseMetadata(String metadataJson) {
        try {
            if (metadataJson == null || metadataJson.isBlank()) {
                return Collections.emptyMap();
            }
            return objectMapper.readValue(metadataJson, MAP_TYPE);
        } catch (Exception ignored) {
            return Collections.emptyMap();
        }
    }

    private boolean acceptByPolicy(Map<String, Object> metadata, RoutingPolicy policy) {
        // 按专项路由过滤检索结果，避免不同专项知识互相污染上下文。
        if (!policy.specialty().equals("default")) {
            String specialty = valueOf(metadata.get("specialty"));
            if (!policy.specialty().equalsIgnoreCase(specialty)) {
                return false;
            }
        }

        List<String> preferredSources = policy.preferredSources();
        if (preferredSources == null || preferredSources.isEmpty()) {
            return true;
        }

        String source = valueOf(metadata.get("source"));
        if (source.isBlank()) {
            return false;
        }
        for (String preferredSource : preferredSources) {
            if (preferredSource.equalsIgnoreCase(source)) {
                return true;
            }
        }
        return false;
    }

    private String buildDedupKey(String content, Map<String, Object> metadata) {
        String chunkId = valueOf(metadata.get("chunkId"));
        if (!chunkId.isBlank()) {
            return chunkId;
        }
        String docId = valueOf(metadata.get("docId"));
        String startOffset = valueOf(metadata.get("startOffset"));
        String endOffset = valueOf(metadata.get("endOffset"));
        if (!docId.isBlank() && !startOffset.isBlank() && !endOffset.isBlank()) {
            return docId + ":" + startOffset + "-" + endOffset;
        }
        return Integer.toHexString(Objects.hash(content));
    }

    private String buildAnchor(Map<String, Object> metadata) {
        String docId = valueOf(metadata.get("docId"));
        String chunkId = valueOf(metadata.get("chunkId"));
        String clauseAnchor = valueOf(metadata.get("clauseAnchor"));
        String pageNo = valueOf(metadata.get("pageNo"));
        String startOffset = valueOf(metadata.get("startOffset"));
        String endOffset = valueOf(metadata.get("endOffset"));

        List<String> anchorParts = new ArrayList<>();
        if (!docId.isBlank()) {
            anchorParts.add("docId=" + docId);
        }
        if (!chunkId.isBlank()) {
            anchorParts.add("chunkId=" + chunkId);
        }
        if (!clauseAnchor.isBlank()) {
            anchorParts.add("clause=" + clauseAnchor);
        }
        if (!pageNo.isBlank()) {
            anchorParts.add("page=" + pageNo);
        }
        if (!startOffset.isBlank() && !endOffset.isBlank()) {
            anchorParts.add("offset=" + startOffset + "-" + endOffset);
        }
        return String.join(", ", anchorParts);
    }

    private String valueOf(Object value) {
        if (value == null) {
            return "";
        }
        return String.valueOf(value).trim().toLowerCase(Locale.ROOT).equals("null")
                ? ""
                : String.valueOf(value).trim();
    }

    private static class Candidate {
        private final String content;
        private final Map<String, Object> metadata;
        private int vectorRank;
        private int lexicalRank;
        private double score;

        private Candidate(String content, Map<String, Object> metadata) {
            this.content = content;
            this.metadata = metadata;
        }
    }
}
