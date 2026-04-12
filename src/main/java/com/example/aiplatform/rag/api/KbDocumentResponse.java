package com.example.aiplatform.rag.api;

import com.example.aiplatform.rag.internal.KbDocument;

import java.time.OffsetDateTime;
import java.util.UUID;

public record KbDocumentResponse(
        UUID id,
        UUID kbId,
        String name,
        String contentType,
        Long fileSize,
        String status,
        String errorMessage,
        Integer chunkCount,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
    public static KbDocumentResponse from(KbDocument doc) {
        return new KbDocumentResponse(
                doc.getId(), doc.getKbId(), doc.getName(), doc.getContentType(),
                doc.getFileSize(), doc.getStatus().name(), doc.getErrorMessage(),
                doc.getChunkCount(), doc.getCreatedAt(), doc.getUpdatedAt()
        );
    }
}
