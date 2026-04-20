package com.hydro.spi;

import java.util.List;

public class OutputSchema {
    private final String schemaName;
    private final List<OutputField> fields;

    public OutputSchema(String schemaName, List<OutputField> fields) {
        this.schemaName = schemaName;
        this.fields = fields;
    }

    public String getSchemaName() {
        return schemaName;
    }

    public List<OutputField> getFields() {
        return fields;
    }
}
