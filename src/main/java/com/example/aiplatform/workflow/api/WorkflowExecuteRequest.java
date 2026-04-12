package com.example.aiplatform.workflow.api;

import java.util.Map;

public record WorkflowExecuteRequest(
        String input,
        Map<String, Object> variables
) {}
