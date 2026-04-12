package com.example.aiplatform.rag.api;

import jakarta.validation.constraints.NotBlank;

public record KnowledgeBaseRequest(
        @NotBlank String name,
        String description
) {}
