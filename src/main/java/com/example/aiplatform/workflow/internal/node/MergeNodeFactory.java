package com.example.aiplatform.workflow.internal.node;

import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.example.aiplatform.workflow.internal.definition.NodeDefinition;
import com.example.aiplatform.workflow.internal.definition.NodeType;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Объединяет несколько строковых значений стейта в одно.
 * Конфигурация: keys (List&lt;String&gt;), outputKey (default "merged"), separator (default "\n\n").
 */
@Component
class MergeNodeFactory implements WorkflowNodeFactory {

    @Override
    public NodeType supports() { return NodeType.MERGE; }

    @Override
    public NodeAction create(NodeDefinition def, UUID tenantId) {
        @SuppressWarnings("unchecked")
        List<String> keys = def.config() != null
                ? (List<String>) def.config().getOrDefault("keys", List.of())
                : List.of();
        String outputKey = def.configString("outputKey", "merged");
        String separator = def.configString("separator", "\n\n");

        return state -> {
            Map<String, Object> data = state.data();
            String merged = keys.stream()
                    .map(k -> data.getOrDefault(k, "").toString())
                    .filter(v -> !v.isBlank())
                    .collect(Collectors.joining(separator));
            return Map.of(outputKey, merged);
        };
    }
}
