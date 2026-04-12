package com.example.aiplatform.workflow.internal.node;

/**
 * Бросается {@code HumanFeedbackNodeFactory} для сигнализации движку о паузе выполнения.
 * Движок перехватывает это исключение, сохраняет снапшот стейта и помечает
 * {@code WorkflowExecution} статусом {@code PAUSED}.
 */
public class HumanFeedbackException extends RuntimeException {

    private final String nodeId;

    public HumanFeedbackException(String nodeId, String prompt) {
        super("Workflow paused at node [" + nodeId + "]: " + prompt);
        this.nodeId = nodeId;
    }

    public String getNodeId() { return nodeId; }
}
