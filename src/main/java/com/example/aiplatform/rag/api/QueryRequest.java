package com.example.aiplatform.rag.api;

import jakarta.validation.constraints.NotBlank;

public record QueryRequest(
        @NotBlank String query,
        int topK
) {
    public QueryRequest {
        if (topK <= 0) topK = 5;
    }
}
