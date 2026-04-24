package com.hydro.api.service.retrieval;

import java.util.Map;

public class HybridRetrievalHit {

    private final String content;
    private final Map<String, Object> metadata;
    private final String anchor;
    private final double score;
    private final int vectorRank;
    private final int lexicalRank;

    public HybridRetrievalHit(String content, Map<String, Object> metadata, String anchor,
                              double score, int vectorRank, int lexicalRank) {
        this.content = content;
        this.metadata = metadata;
        this.anchor = anchor;
        this.score = score;
        this.vectorRank = vectorRank;
        this.lexicalRank = lexicalRank;
    }

    public String getContent() {
        return content;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }

    public String getAnchor() {
        return anchor;
    }

    public double getScore() {
        return score;
    }

    public int getVectorRank() {
        return vectorRank;
    }

    public int getLexicalRank() {
        return lexicalRank;
    }
}
