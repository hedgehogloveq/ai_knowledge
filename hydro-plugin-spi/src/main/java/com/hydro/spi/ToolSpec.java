package com.hydro.spi;

import java.util.List;

public class ToolSpec {
    private final String code;
    private final String name;
    private final String description;
    private final List<String> inputs;

    public ToolSpec(String code, String name, String description, List<String> inputs) {
        this.code = code;
        this.name = name;
        this.description = description;
        this.inputs = inputs;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public List<String> getInputs() {
        return inputs;
    }
}
