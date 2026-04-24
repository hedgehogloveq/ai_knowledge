package com.hydro.api.dto.eval;

import java.util.List;

public class RagEvalCaseResult {

    private final String id;
    private final String question;
    private final String specialty;
    private final Integer topK;
    private final List<String> retrievedDocIds;
    private final List<String> retrievedAnchors;
    private final Double recallAtK;
    private final Double citationAccuracy;

    public RagEvalCaseResult(String id, String question, String specialty, Integer topK,
                             List<String> retrievedDocIds, List<String> retrievedAnchors,
                             Double recallAtK, Double citationAccuracy) {
        this.id = id;
        this.question = question;
        this.specialty = specialty;
        this.topK = topK;
        this.retrievedDocIds = retrievedDocIds;
        this.retrievedAnchors = retrievedAnchors;
        this.recallAtK = recallAtK;
        this.citationAccuracy = citationAccuracy;
    }

    public String getId() {
        return id;
    }

    public String getQuestion() {
        return question;
    }

    public String getSpecialty() {
        return specialty;
    }

    public Integer getTopK() {
        return topK;
    }

    public List<String> getRetrievedDocIds() {
        return retrievedDocIds;
    }

    public List<String> getRetrievedAnchors() {
        return retrievedAnchors;
    }

    public Double getRecallAtK() {
        return recallAtK;
    }

    public Double getCitationAccuracy() {
        return citationAccuracy;
    }
}
