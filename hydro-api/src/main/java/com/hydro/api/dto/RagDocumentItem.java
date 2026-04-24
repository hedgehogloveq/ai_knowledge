package com.hydro.api.dto;

import jakarta.validation.constraints.NotBlank;

public class RagDocumentItem {

    @NotBlank
    private String docId;

    @NotBlank
    private String title;

    @NotBlank
    private String source;

    @NotBlank
    private String specialty;

    @NotBlank
    private String content;

    private Integer pageNo;

    private String clauseAnchor;

    public String getDocId() {
        return docId;
    }

    public void setDocId(String docId) {
        this.docId = docId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public String getSpecialty() {
        return specialty;
    }

    public void setSpecialty(String specialty) {
        this.specialty = specialty;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public Integer getPageNo() {
        return pageNo;
    }

    public void setPageNo(Integer pageNo) {
        this.pageNo = pageNo;
    }

    public String getClauseAnchor() {
        return clauseAnchor;
    }

    public void setClauseAnchor(String clauseAnchor) {
        this.clauseAnchor = clauseAnchor;
    }
}
