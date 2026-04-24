package com.hydro.api.service.query;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class QueryRewriteService {

    private static final List<String> AMBIGUOUS_MARKERS = List.of(
            "如何", "怎么", "哪些", "哪些方面", "综合", "路径", "措施", "建议", "是否", "影响", "怎么做"
    );

    private final ChatClient.Builder chatClientBuilder;
    private final boolean enabled;
    private final int minLength;
    private final int maxOutputLength;

    public QueryRewriteService(ChatClient.Builder chatClientBuilder,
                               @Value("${hydro.rag.query-rewrite.enabled:true}") boolean enabled,
                               @Value("${hydro.rag.query-rewrite.min-length:22}") int minLength,
                               @Value("${hydro.rag.query-rewrite.max-output-length:80}") int maxOutputLength) {
        this.chatClientBuilder = chatClientBuilder;
        this.enabled = enabled;
        this.minLength = Math.max(8, minLength);
        this.maxOutputLength = Math.max(24, maxOutputLength);
    }

    public RewriteResult rewriteForRetrieval(String question, String specialty) {
        String original = safe(question);
        if (original.isBlank()) {
            return new RewriteResult("", false, "empty-question");
        }
        if (!enabled) {
            return new RewriteResult(original, false, "disabled");
        }
        if (!shouldRewrite(original)) {
            return new RewriteResult(original, false, "heuristic-skip");
        }

        try {
            String rewritten = callRewriteModel(original, specialty);
            if (rewritten.isBlank()) {
                return new RewriteResult(original, false, "llm-empty");
            }
            if (rewritten.equals(original)) {
                return new RewriteResult(original, false, "same-as-original");
            }
            return new RewriteResult(rewritten, true, "rewritten");
        } catch (Exception ignored) {
            return new RewriteResult(original, false, "llm-failed");
        }
    }

    // 仅在长问题、跨句问题或明显模糊问法触发重写，减少不必要的 LLM 调用。
    private boolean shouldRewrite(String question) {
        if (question.length() >= minLength) {
            return true;
        }
        if (question.contains("\n") || question.contains("；") || question.contains(";")) {
            return true;
        }
        int markerHits = 0;
        for (String marker : AMBIGUOUS_MARKERS) {
            if (question.contains(marker)) {
                markerHits++;
            }
        }
        return markerHits >= 2;
    }

    private String callRewriteModel(String question, String specialty) {
        String systemPrompt = "你是检索查询重写器。"
                + "将用户问题改写为适合知识库检索的一句话查询，保留时间、对象、约束词。"
                + "禁止扩展事实，不要回答问题。";
        String userPrompt = "专项: " + safe(specialty) + "\n"
                + "原问题: " + question + "\n"
                + "请输出单行检索查询，不超过" + maxOutputLength + "字。";

        String rewritten = chatClientBuilder.build()
                .prompt()
                .system(systemPrompt)
                .user(userPrompt)
                .call()
                .content();

        if (rewritten == null) {
            return "";
        }

        String singleLine = rewritten
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .trim();
        int breakPos = singleLine.indexOf('\n');
        if (breakPos >= 0) {
            singleLine = singleLine.substring(0, breakPos).trim();
        }
        if (singleLine.length() > maxOutputLength) {
            singleLine = singleLine.substring(0, maxOutputLength).trim();
        }
        return singleLine;
    }

    private String safe(String text) {
        return text == null ? "" : text.trim();
    }

    public record RewriteResult(String query, boolean rewritten, String reason) {
    }
}
