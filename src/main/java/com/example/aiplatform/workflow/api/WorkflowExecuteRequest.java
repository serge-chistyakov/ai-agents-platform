package com.example.aiplatform.workflow.api;

import java.util.Map;

public record WorkflowExecuteRequest(
        Map<String, Object> input,
        Map<String, Object> variables
) {}
