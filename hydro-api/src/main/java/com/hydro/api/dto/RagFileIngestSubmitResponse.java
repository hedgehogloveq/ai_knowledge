package com.hydro.api.dto;

public class RagFileIngestSubmitResponse {

    private final String taskId;
    private final String status;
    private final String message;

    public RagFileIngestSubmitResponse(String taskId, String status, String message) {
        this.taskId = taskId;
        this.status = status;
        this.message = message;
    }

    public String getTaskId() {
        return taskId;
    }

    public String getStatus() {
        return status;
    }

    public String getMessage() {
        return message;
    }
}
