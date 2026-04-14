package com.example.aiplatform.workflow.internal.node;

import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.example.aiplatform.workflow.internal.definition.NodeDefinition;
import com.example.aiplatform.workflow.internal.definition.NodeType;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

/**
 * Приостанавливает выполнение воркфлоу и ждёт ввода пользователя.
 *
 * <p>Узел записывает промпт в стейт ({@code __humanPrompt__}) и завершается нормально.
 * Фактическое прерывание графа осуществляет StateGraph через механизм {@code interruptsAfter},
 * зарегистрированный в {@link com.example.aiplatform.workflow.internal.WorkflowGraphBuilder}.
 *
 * <p>При resume: {@code state["humanInput"]} содержит ответ пользователя,
 * выполнение продолжается со следующего узла.
 */
@Component
class HumanFeedbackNodeFactory implements WorkflowNodeFactory {

    @Override
    public NodeType supports() { return NodeType.HUMAN_FEEDBACK; }

    @Override
    public NodeAction create(NodeDefinition def, UUID tenantId) {
        String prompt = def.configString("prompt", "Please provide input to continue.");
        return state -> Map.of("__humanPrompt__", prompt);
    }
}
