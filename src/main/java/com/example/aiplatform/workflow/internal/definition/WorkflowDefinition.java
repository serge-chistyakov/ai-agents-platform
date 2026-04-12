package com.example.aiplatform.workflow.internal.definition;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * JSON-представление воркфлоу: список узлов + рёбра + точка входа.
 * Сериализуется в JSONB-колонку таблицы {@code workflows}.
 */
public record WorkflowDefinition(
        @JsonProperty("startNodeId") String startNodeId,
        @JsonProperty("nodes")       List<NodeDefinition> nodes,
        @JsonProperty("edges")       List<EdgeDefinition> edges
) {
    @JsonCreator
    public WorkflowDefinition {}

    /** Возвращает узел по id или null. */
    public NodeDefinition findNode(String nodeId) {
        if (nodes == null) return null;
        return nodes.stream()
                .filter(n -> n.id().equals(nodeId))
                .findFirst()
                .orElse(null);
    }

    /** Все рёбра из данного узла. */
    public List<EdgeDefinition> edgesFrom(String nodeId) {
        if (edges == null) return List.of();
        return edges.stream()
                .filter(e -> e.from().equals(nodeId))
                .toList();
    }

    /** Быстрый lookup: nodeId → NodeDefinition. */
    public Map<String, NodeDefinition> nodeMap() {
        if (nodes == null) return Map.of();
        return nodes.stream().collect(Collectors.toMap(NodeDefinition::id, n -> n));
    }
}
