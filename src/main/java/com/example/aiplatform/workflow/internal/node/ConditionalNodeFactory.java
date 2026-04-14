package com.example.aiplatform.workflow.internal.node;

import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.example.aiplatform.workflow.internal.definition.NodeDefinition;
import com.example.aiplatform.workflow.internal.definition.NodeType;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

/**
 * Вычисляет условие (SpEL) и записывает результат в стейт.
 * Конфигурация: condition (SpEL-выражение), outputKey (default "branch").
 * Результат — Boolean или String — кладётся в стейт.
 * Последующие conditional-рёбра могут маршрутизировать по значению outputKey.
 */
@Component
class ConditionalNodeFactory implements WorkflowNodeFactory {

    private final ExpressionParser parser = new SpelExpressionParser();

    @Override
    public NodeType supports() { return NodeType.CONDITION; }

    @Override
    public NodeAction create(NodeDefinition def, UUID tenantId) {
        String condition = def.configString("condition", "true");
        String outputKey = def.configString("outputKey", "branch");

        return state -> {
            StandardEvaluationContext evalCtx = new StandardEvaluationContext();
            evalCtx.setVariable("state", state.data());
            Object result = parser.parseExpression(condition).getValue(evalCtx);
            return Map.of(outputKey, result != null ? result : false);
        };
    }
}
