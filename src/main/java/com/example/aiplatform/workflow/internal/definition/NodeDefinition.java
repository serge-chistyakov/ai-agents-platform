package com.example.aiplatform.workflow.internal.definition;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Map;

/**
 * Описание одного узла в графе воркфлоу.
 *
 * @param id     уникальный идентификатор узла внутри воркфлоу
 * @param type   тип узла (NodeType)
 * @param config тип-специфичная конфигурация (url, agentId, query и т.д.)
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record NodeDefinition(
        @JsonProperty("id")     String id,
        @JsonProperty("type")   NodeType type,
        @JsonProperty("config") Map<String, Object> config
) {
    @JsonCreator
    public NodeDefinition {}

    /** Удобный helper для чтения строкового поля конфигурации. */
    public String configString(String key) {
        Object val = config == null ? null : config.get(key);
        return val == null ? null : val.toString();
    }

    /** Удобный helper для чтения строкового поля конфигурации с дефолтом. */
    public String configString(String key, String defaultValue) {
        String v = configString(key);
        return v == null ? defaultValue : v;
    }
}
