package com.hydro.api.service.file;

import java.time.Instant;

public class FileIngestTask {

    private final String taskId;
    private final String fileName;
    private final String docId;
    private final String specialty;
    private final String source;
    private final Instant createdAt;

    private volatile FileIngestTaskStatus status;
    private volatile Instant startedAt;
    private volatile Instant finishedAt;
    private volatile Integer ingestedChunks;
    private volatile String errorMessage;

    public FileIngestTask(String taskId, String fileName, String docId, String specialty, String source) {
        this.taskId = taskId;
        this.fileName = fileName;
        this.docId = docId;
        this.specialty = specialty;
        this.source = source;
        this.createdAt = Instant.now();
        this.status = FileIngestTaskStatus.PENDING;
    }

    public synchronized void markRunning() {
        this.status = FileIngestTaskStatus.RUNNING;
        this.startedAt = Instant.now();
    }

    public synchronized void markSuccess(int ingestedChunks) {
        this.status = FileIngestTaskStatus.SUCCESS;
        this.ingestedChunks = ingestedChunks;
        this.finishedAt = Instant.now();
    }

    public synchronized void markFailed(String errorMessage) {
        this.status = FileIngestTaskStatus.FAILED;
        this.errorMessage = errorMessage;
        this.finishedAt = Instant.now();
    }

    public String getTaskId() {
        return taskId;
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

    public Instant getCreatedAt() {
        return createdAt;
    }

    public FileIngestTaskStatus getStatus() {
        return status;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getFinishedAt() {
        return finishedAt;
    }

    public Integer getIngestedChunks() {
        return ingestedChunks;
    }

    public String getErrorMessage() {
        return errorMessage;
    }
}
