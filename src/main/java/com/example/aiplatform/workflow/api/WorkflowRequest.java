package com.example.aiplatform.workflow.api;

import com.example.aiplatform.workflow.internal.definition.WorkflowDefinition;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record WorkflowRequest(
        @NotBlank String name,
        String description,
        @NotNull WorkflowDefinition definition
) {}
