package com.example.aiplatform.agent.api;

import com.example.aiplatform.agent.internal.ProviderType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ModelProviderRequest(
        @NotBlank String name,
        @NotNull ProviderType type,
        String baseUrl,
        String apiKey,
        String defaultModel
) {}
