package com.hydro.spi;

public class RuleSpec {
    private final String code;
    private final String description;
    private final String sourceType;
    private final String severity;

    public RuleSpec(String code, String description, String sourceType, String severity) {
        this.code = code;
        this.description = description;
        this.sourceType = sourceType;
        this.severity = severity;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public String getSourceType() {
        return sourceType;
    }

    public String getSeverity() {
        return severity;
    }
}
