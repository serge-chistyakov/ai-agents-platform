package com.example.aiplatform.workflow.api;

import com.example.aiplatform.workflow.internal.WorkflowNodeLog;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

public record NodeLogResponse(
        UUID id,
        String nodeId,
        String nodeType,
        String status,
        Map<String, Object> inputState,
        Map<String, Object> outputState,
        String errorMessage,
        OffsetDateTime startedAt,
        OffsetDateTime completedAt,
        Long durationMs
) {
    public static NodeLogResponse from(WorkflowNodeLog l) {
        return new NodeLogResponse(
                l.getId(), l.getNodeId(), l.getNodeType(),
                l.getStatus().name(), l.getInputState(), l.getOutputState(),
                l.getErrorMessage(), l.getStartedAt(), l.getCompletedAt(), l.getDurationMs()
        );
    }
}
