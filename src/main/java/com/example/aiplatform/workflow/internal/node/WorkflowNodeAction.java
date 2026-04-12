package com.example.aiplatform.workflow.internal.node;

import java.util.Map;

/**
 * Действие узла воркфлоу: принимает текущий state, возвращает изменения state (дельта).
 * Движок делает shallow-merge: {@code state.putAll(delta)}.
 */
@FunctionalInterface
public interface WorkflowNodeAction {
    Map<String, Object> execute(Map<String, Object> state, NodeExecutionContext ctx) throws Exception;
}
