package com.example.aiplatform.rag.api;

import jakarta.validation.constraints.NotBlank;

public record KbDocumentRequest(
        @NotBlank String name,
        @NotBlank String content,
        String contentType
) {}
