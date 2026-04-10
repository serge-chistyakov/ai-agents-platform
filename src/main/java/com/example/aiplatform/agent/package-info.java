/**
 * Agent module — UC6: agent config, model provider registry, ChatModelRegistry.
 * Публичный API: пакет {@code agent.api}.
 *
 * FilterDef задаётся один раз на уровне пакета, @Filter используется на каждой entity.
 */
@org.springframework.modulith.ApplicationModule(displayName = "Agent")
@org.hibernate.annotations.FilterDef(
        name = "tenantFilter",
        parameters = @org.hibernate.annotations.ParamDef(name = "tenantId", type = java.util.UUID.class)
)
package com.example.aiplatform.agent;
