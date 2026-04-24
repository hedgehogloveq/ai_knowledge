package com.hydro.api.dto.eval;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import java.util.List;

public class RagEvalCaseRequest {

    @NotBlank
    private String id;

    @NotBlank
    private String question;

    private String specialty = "basin-planning";

    @Min(1)
    private Integer topK = 4;

    private List<String> expectedDocIds;

    private List<String> expectedAnchors;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getQuestion() {
        return question;
    }

    public void setQuestion(String question) {
        this.question = question;
    }

    public String getSpecialty() {
        return specialty;
    }

    public void setSpecialty(String specialty) {
        this.specialty = specialty;
    }

    public Integer getTopK() {
        return topK;
    }

    public void setTopK(Integer topK) {
        this.topK = topK;
    }

    public List<String> getExpectedDocIds() {
        return expectedDocIds;
    }

    public void setExpectedDocIds(List<String> expectedDocIds) {
        this.expectedDocIds = expectedDocIds;
    }

    public List<String> getExpectedAnchors() {
        return expectedAnchors;
    }

    public void setExpectedAnchors(List<String> expectedAnchors) {
        this.expectedAnchors = expectedAnchors;
    }
}
