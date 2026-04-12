package com.example.aiplatform.rag.api;

import java.util.List;
import java.util.Map;

public record QueryResponse(
        String query,
        List<ChunkResult> results
) {
    public record ChunkResult(String content, Map<String, Object> metadata, double score) {}
}
