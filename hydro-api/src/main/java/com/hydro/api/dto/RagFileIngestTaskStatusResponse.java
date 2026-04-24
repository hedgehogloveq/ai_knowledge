package com.hydro.api.dto;

public class RagFileIngestTaskStatusResponse {

    private final String taskId;
    private final String status;
    private final String fileName;
    private final String docId;
    private final String specialty;
    private final String source;
    private final Integer ingestedChunks;
    private final String errorMessage;
    private final String createdAt;
    private final String startedAt;
    private final String finishedAt;

    public RagFileIngestTaskStatusResponse(String taskId, String status, String fileName, String docId,
                                           String specialty, String source, Integer ingestedChunks,
                                           String errorMessage, String createdAt, String startedAt,
                                           String finishedAt) {
        this.taskId = taskId;
        this.status = status;
        this.fileName = fileName;
        this.docId = docId;
        this.specialty = specialty;
        this.source = source;
        this.ingestedChunks = ingestedChunks;
        this.errorMessage = errorMessage;
        this.createdAt = createdAt;
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
    }

    public String getTaskId() {
        return taskId;
    }

    public String getStatus() {
        return status;
    }

    public String getFileName() {
        return fileName;
    }

    public String getDocId() {
        return docId;
    }

    public String getSpecialty() {
        return specialty;
    }

    public String getSource() {
        return source;
    }

    public Integer getIngestedChunks() {
        return ingestedChunks;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public String getStartedAt() {
        return startedAt;
    }

    public String getFinishedAt() {
        return finishedAt;
    }
}
