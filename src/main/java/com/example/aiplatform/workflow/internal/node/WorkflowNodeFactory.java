package com.example.aiplatform.workflow.internal.node;

import com.example.aiplatform.workflow.internal.definition.NodeDefinition;
import com.example.aiplatform.workflow.internal.definition.NodeType;

import java.util.UUID;

/**
 * Фабрика узлов: создаёт {@link WorkflowNodeAction} для конкретного типа узла.
 */
public interface WorkflowNodeFactory {
    NodeType supports();
    WorkflowNodeAction create(NodeDefinition definition, UUID tenantId);
}
