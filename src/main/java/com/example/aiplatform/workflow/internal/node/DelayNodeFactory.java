package com.example.aiplatform.workflow.internal.node;

import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.example.aiplatform.workflow.internal.definition.NodeDefinition;
import com.example.aiplatform.workflow.internal.definition.NodeType;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

/**
 * Задержка выполнения (таймер).
 * Конфигурация: milliseconds (long, default 1000).
 */
@Component
class DelayNodeFactory implements WorkflowNodeFactory {

    @Override
    public NodeType supports() { return NodeType.DELAY; }

    @Override
    public NodeAction create(NodeDefinition def, UUID tenantId) {
        long ms = def.config() != null
                ? ((Number) def.config().getOrDefault("milliseconds", 1000L)).longValue()
                : 1000L;

        return state -> {
            Thread.sleep(ms);
            return Map.of();
        };
    }
}
