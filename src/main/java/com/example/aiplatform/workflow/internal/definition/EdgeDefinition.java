package com.example.aiplatform.workflow.internal.definition;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Ребро графа воркфлоу.
 *
 * @param from      исходный узел (nodeId)
 * @param to        целевой узел (nodeId или {@code __END__})
 * @param condition опциональное SpEL-условие на стейте (null = безусловный переход)
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record EdgeDefinition(
        @JsonProperty("from")      String from,
        @JsonProperty("to")        String to,
        @JsonProperty("condition") String condition
) {
    @JsonCreator
    public EdgeDefinition {}

    public boolean isConditional() {
        return condition != null && !condition.isBlank();
    }
}
