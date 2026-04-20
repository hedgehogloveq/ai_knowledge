package com.hydro.spi;

import java.util.List;
import java.util.Set;

public interface SpecialtyPlugin {

    String name();

    Set<TaskType> supportedTasks();

    List<ToolSpec> registerTools();

    List<RuleSpec> registerRules();

    OutputSchema outputSchema();

    List<PromptTemplate> promptTemplates();
}
