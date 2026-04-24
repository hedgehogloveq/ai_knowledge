package com.hydro.api.service.eval;

import com.hydro.api.dto.eval.RagEvalCaseRequest;
import com.hydro.api.dto.eval.RagEvalCaseResult;
import com.hydro.api.dto.eval.RagEvalSummary;
import com.hydro.api.dto.eval.RagOfflineEvalRequest;
import com.hydro.api.dto.eval.RagOfflineEvalResponse;
import com.hydro.api.service.query.QueryRewriteService;
import com.hydro.api.service.retrieval.HybridRetrievalHit;
import com.hydro.api.service.retrieval.HybridRetrievalService;
import com.hydro.api.service.routing.RoutingPolicy;
import com.hydro.api.service.routing.SpecialtyRoutingService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class RagOfflineEvalService {

    private final HybridRetrievalService hybridRetrievalService;
    private final SpecialtyRoutingService specialtyRoutingService;
    private final QueryRewriteService queryRewriteService;

    public RagOfflineEvalService(HybridRetrievalService hybridRetrievalService,
                                 SpecialtyRoutingService specialtyRoutingService,
                                 QueryRewriteService queryRewriteService) {
        this.hybridRetrievalService = hybridRetrievalService;
        this.specialtyRoutingService = specialtyRoutingService;
        this.queryRewriteService = queryRewriteService;
    }

    public RagOfflineEvalResponse evaluate(RagOfflineEvalRequest request) {
        List<RagEvalCaseResult> caseResults = new ArrayList<>();

        double recallSum = 0D;
        int recallCaseCount = 0;
        double citationAccSum = 0D;
        int citationCaseCount = 0;

        for (RagEvalCaseRequest evalCase : request.getCases()) {
            RoutingPolicy policy = specialtyRoutingService.resolve(evalCase.getSpecialty());
            QueryRewriteService.RewriteResult rewriteResult = queryRewriteService
                    .rewriteForRetrieval(evalCase.getQuestion(), policy.specialty());

            List<HybridRetrievalHit> hits = hybridRetrievalService.retrieve(
                    rewriteResult.query(),
                    evalCase.getTopK(),
                    policy
            );
            if (hits.isEmpty() && rewriteResult.rewritten()) {
                hits = hybridRetrievalService.retrieve(
                        evalCase.getQuestion(),
                        evalCase.getTopK(),
                        policy
                );
            }

            List<String> retrievedDocIds = extractDocIds(hits);
            List<String> retrievedAnchors = extractAnchors(hits);

            Double recallAtK = computeRecallAtK(evalCase.getExpectedDocIds(), retrievedDocIds);
            if (recallAtK != null) {
                recallSum += recallAtK;
                recallCaseCount++;
            }

            Double citationAccuracy = computeCitationAccuracy(evalCase.getExpectedAnchors(), retrievedAnchors);
            if (citationAccuracy != null) {
                citationAccSum += citationAccuracy;
                citationCaseCount++;
            }

            caseResults.add(new RagEvalCaseResult(
                    evalCase.getId(),
                    evalCase.getQuestion(),
                    policy.specialty(),
                    evalCase.getTopK(),
                    retrievedDocIds,
                    retrievedAnchors,
                    recallAtK,
                    citationAccuracy
            ));
        }

        RagEvalSummary summary = new RagEvalSummary(
                caseResults.size(),
                recallCaseCount,
                citationCaseCount,
                recallCaseCount == 0 ? null : round4(recallSum / recallCaseCount),
                citationCaseCount == 0 ? null : round4(citationAccSum / citationCaseCount)
        );

        return new RagOfflineEvalResponse(summary, caseResults);
    }

    private List<String> extractDocIds(List<HybridRetrievalHit> hits) {
        Set<String> dedup = new LinkedHashSet<>();
        for (HybridRetrievalHit hit : hits) {
            Map<String, Object> metadata = hit.getMetadata();
            if (metadata == null) {
                continue;
            }
            Object docId = metadata.get("docId");
            if (docId == null) {
                continue;
            }
            String value = String.valueOf(docId).trim();
            if (!value.isBlank()) {
                dedup.add(value);
            }
        }
        return new ArrayList<>(dedup);
    }

    private List<String> extractAnchors(List<HybridRetrievalHit> hits) {
        List<String> anchors = new ArrayList<>();
        for (HybridRetrievalHit hit : hits) {
            String anchor = hit.getAnchor();
            if (anchor != null && !anchor.isBlank()) {
                anchors.add(anchor);
            }
        }
        return anchors;
    }

    private Double computeRecallAtK(List<String> expectedDocIds, List<String> retrievedDocIds) {
        if (expectedDocIds == null || expectedDocIds.isEmpty()) {
            return null;
        }
        Set<String> expected = normalizeSet(expectedDocIds);
        if (expected.isEmpty()) {
            return null;
        }

        Set<String> retrieved = normalizeSet(retrievedDocIds);
        int hitCount = 0;
        for (String docId : expected) {
            if (retrieved.contains(docId)) {
                hitCount++;
            }
        }
        return round4(((double) hitCount) / expected.size());
    }

    private Double computeCitationAccuracy(List<String> expectedAnchors, List<String> retrievedAnchors) {
        if (expectedAnchors == null || expectedAnchors.isEmpty()) {
            return null;
        }
        if (retrievedAnchors == null || retrievedAnchors.isEmpty()) {
            return 0D;
        }

        Set<String> expected = normalizeSet(expectedAnchors);
        if (expected.isEmpty()) {
            return null;
        }

        int matched = 0;
        for (String retrievedAnchor : retrievedAnchors) {
            String normalizedRetrieved = normalizeAnchor(retrievedAnchor);
            if (normalizedRetrieved.isBlank()) {
                continue;
            }
            if (matchesAnyExpected(normalizedRetrieved, expected)) {
                matched++;
            }
        }

        // 这里用“命中引用数 / 返回引用总数”作为 Citation Accuracy（精确率口径）。
        return round4(((double) matched) / retrievedAnchors.size());
    }

    private boolean matchesAnyExpected(String retrievedAnchor, Set<String> expectedAnchors) {
        for (String expectedAnchor : expectedAnchors) {
            if (retrievedAnchor.contains(expectedAnchor) || expectedAnchor.contains(retrievedAnchor)) {
                return true;
            }
        }
        return false;
    }

    private Set<String> normalizeSet(List<String> values) {
        Set<String> set = new LinkedHashSet<>();
        if (values == null) {
            return set;
        }
        for (String value : values) {
            if (value == null) {
                continue;
            }
            String normalized = normalizeAnchor(value);
            if (!normalized.isBlank()) {
                set.add(normalized);
            }
        }
        return set;
    }

    private String normalizeAnchor(String value) {
        return value == null
                ? ""
                : value.replaceAll("\\s+", "")
                .replace("，", ",")
                .replace("：", ":")
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    private double round4(double value) {
        return Math.round(value * 10000D) / 10000D;
    }
}
