package com.hydro.api.dto.eval;

public class RagEvalSummary {

    private final int totalCases;
    private final int recallCaseCount;
    private final int citationCaseCount;
    private final Double avgRecallAtK;
    private final Double avgCitationAccuracy;

    public RagEvalSummary(int totalCases, int recallCaseCount, int citationCaseCount,
                          Double avgRecallAtK, Double avgCitationAccuracy) {
        this.totalCases = totalCases;
        this.recallCaseCount = recallCaseCount;
        this.citationCaseCount = citationCaseCount;
        this.avgRecallAtK = avgRecallAtK;
        this.avgCitationAccuracy = avgCitationAccuracy;
    }

    public int getTotalCases() {
        return totalCases;
    }

    public int getRecallCaseCount() {
        return recallCaseCount;
    }

    public int getCitationCaseCount() {
        return citationCaseCount;
    }

    public Double getAvgRecallAtK() {
        return avgRecallAtK;
    }

    public Double getAvgCitationAccuracy() {
        return avgCitationAccuracy;
    }
}
