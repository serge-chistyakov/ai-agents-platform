package com.example.aiplatform.tools.api;

import com.example.aiplatform.tools.internal.ToolType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

public record ToolRequest(
        @NotBlank String name,
        @NotBlank String description,
        @NotNull ToolType type,
        Map<String, Object> definition
) {}
