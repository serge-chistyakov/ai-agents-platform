package com.example.aiplatform.tools.api;

import com.example.aiplatform.tools.internal.ToolDef;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

public record ToolResponse(
        UUID id,
        UUID tenantId,
        String name,
        String description,
        String type,
        Map<String, Object> definition,
        boolean isActive,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
    public static ToolResponse from(ToolDef tool) {
        return new ToolResponse(
                tool.getId(), tool.getTenantId(), tool.getName(), tool.getDescription(),
                tool.getType().name(), tool.getDefinition(), tool.isActive(),
                tool.getCreatedAt(), tool.getUpdatedAt()
        );
    }
}
