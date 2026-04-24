package com.hydro.api.service.citation;

import com.hydro.api.service.retrieval.HybridRetrievalHit;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class CitationPostProcessor {

    public String enforceExactAnchors(String answer, List<HybridRetrievalHit> hits) {
        StringBuilder builder = new StringBuilder(answer == null ? "" : answer.trim());
        builder.append("\n\n证据锚点（系统补全）:\n");

        // 统一输出可核查锚点，避免回答只给“[1]”但缺少落地定位信息。
        for (int i = 0; i < hits.size(); i++) {
            HybridRetrievalHit hit = hits.get(i);
            builder.append("[")
                    .append(i + 1)
                    .append("] ")
                    .append(hit.getAnchor().isBlank() ? "未提供锚点元数据" : hit.getAnchor())
                    .append("\n");
        }
        return builder.toString().trim();
    }
}
