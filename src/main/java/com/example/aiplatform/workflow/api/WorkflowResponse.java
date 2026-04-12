package com.example.aiplatform.workflow.api;

import com.example.aiplatform.workflow.internal.Workflow;
import com.example.aiplatform.workflow.internal.definition.WorkflowDefinition;

import java.time.OffsetDateTime;
import java.util.UUID;

public record WorkflowResponse(
        UUID id,
        String name,
        String description,
        WorkflowDefinition definition,
        int version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
    public static WorkflowResponse from(Workflow w) {
        return new WorkflowResponse(
                w.getId(), w.getName(), w.getDescription(),
                w.getDefinition(), w.getVersion(),
                w.getCreatedAt(), w.getUpdatedAt()
        );
    }
}
