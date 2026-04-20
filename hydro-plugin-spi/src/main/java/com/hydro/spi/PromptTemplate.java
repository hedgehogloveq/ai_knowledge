package com.hydro.spi;

public class PromptTemplate {
    private final String taskCode;
    private final String template;

    public PromptTemplate(String taskCode, String template) {
        this.taskCode = taskCode;
        this.template = template;
    }

    public String getTaskCode() {
        return taskCode;
    }

    public String getTemplate() {
        return template;
    }
}
