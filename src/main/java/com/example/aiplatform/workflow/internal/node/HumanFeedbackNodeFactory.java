package com.example.aiplatform.workflow.internal.node;

import com.example.aiplatform.workflow.internal.definition.NodeDefinition;
import com.example.aiplatform.workflow.internal.definition.NodeType;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

/**
 * Приостанавливает выполнение воркфлоу и ждёт ввода от пользователя.
 * Конфигурация: prompt (сообщение пользователю).
 * При вызове бросает {@link HumanFeedbackException} — движок перехватывает её,
 * сохраняет снапшот стейта и помечает выполнение статусом PAUSED.
 *
 * При resume: стейт восстанавливается, {@code state["humanInput"]} содержит ответ пользователя,
 * выполнение продолжается со следующего узла.
 */
@Component
class HumanFeedbackNodeFactory implements WorkflowNodeFactory {

    @Override
    public NodeType supports() { return NodeType.HUMAN_FEEDBACK; }

    @Override
    public WorkflowNodeAction create(NodeDefinition def, UUID tenantId) {
        String prompt = def.configString("prompt", "Please provide input to continue.");
        return (state, ctx) -> {
            throw new HumanFeedbackException(ctx.nodeId(), prompt);
        };
    }
}
