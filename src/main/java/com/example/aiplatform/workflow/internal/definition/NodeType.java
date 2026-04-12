package com.example.aiplatform.workflow.internal.definition;

/**
 * Типы узлов графа воркфлоу.
 * Детерминированные: HTTP_CALL, TRANSFORM, CONDITION, VALIDATOR, KAFKA_PUBLISH, DATABASE, MERGE, DELAY.
 * Недетерминированные: LLM, CLASSIFIER, RAG, AGENT, TOOL_CALLING, HUMAN_FEEDBACK.
 */
public enum NodeType {
    // Deterministic
    HTTP_CALL,
    TRANSFORM,
    CONDITION,
    VALIDATOR,
    KAFKA_PUBLISH,
    DATABASE,
    MERGE,
    DELAY,
    // Non-deterministic
    LLM,
    CLASSIFIER,
    RAG,
    AGENT,
    TOOL_CALLING,
    HUMAN_FEEDBACK
}
