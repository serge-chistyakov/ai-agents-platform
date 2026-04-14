package com.example.aiplatform.workflow.internal.node;

import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.example.aiplatform.workflow.internal.definition.NodeDefinition;
import com.example.aiplatform.workflow.internal.definition.NodeType;

import java.util.UUID;

/**
 * Фабрика узлов: создаёт {@link NodeAction} для конкретного типа узла.
 * <p>
 * {@link NodeAction} — интерфейс из spring-ai-alibaba-graph-core.
 * Получает {@link com.alibaba.cloud.ai.graph.OverAllState}, возвращает дельту стейта.
 */
public interface WorkflowNodeFactory {
    NodeType supports();
    NodeAction create(NodeDefinition definition, UUID tenantId);
}
