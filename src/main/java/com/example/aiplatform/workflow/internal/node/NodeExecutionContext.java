package com.example.aiplatform.workflow.internal.node;

import java.util.UUID;

/**
 * Контекст выполнения узла, передаётся в каждый {@link WorkflowNodeAction}.
 *
 * @param executionId идентификатор текущего запуска воркфлоу
 * @param nodeId      идентификатор узла
 * @param tenantId    текущий тенант
 */
public record NodeExecutionContext(
        UUID executionId,
        String nodeId,
        UUID tenantId
) {}
