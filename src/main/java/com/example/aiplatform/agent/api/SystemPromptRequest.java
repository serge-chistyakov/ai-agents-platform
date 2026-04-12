package com.example.aiplatform.agent.api;

import jakarta.validation.constraints.NotBlank;

public record SystemPromptRequest(
        @NotBlank String name,
        @NotBlank String content
) {}
