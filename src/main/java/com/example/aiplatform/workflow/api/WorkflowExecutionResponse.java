package com.example.aiplatform.workflow.api;

import com.example.aiplatform.workflow.internal.WorkflowExecution;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record WorkflowExecutionResponse(
        UUID id,
        UUID workflowId,
        String status,
        Map<String, Object> input,
        Map<String, Object> output,
        String pausedAtNode,
        String errorMessage,
        OffsetDateTime startedAt,
        OffsetDateTime completedAt,
        List<NodeLogResponse> logs
) {
    public static WorkflowExecutionResponse from(WorkflowExecution e, List<NodeLogResponse> logs) {
        return new WorkflowExecutionResponse(
                e.getId(), e.getWorkflowId(), e.getStatus().name(),
                e.getInput(), e.getOutput(), e.getPausedAtNode(),
                e.getErrorMessage(), e.getStartedAt(), e.getCompletedAt(),
                logs
        );
    }

    public static WorkflowExecutionResponse from(WorkflowExecution e) {
        return from(e, List.of());
    }
}
