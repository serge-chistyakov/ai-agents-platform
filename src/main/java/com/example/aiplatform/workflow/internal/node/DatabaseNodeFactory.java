package com.example.aiplatform.workflow.internal.node;

import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.example.aiplatform.workflow.internal.definition.NodeDefinition;
import com.example.aiplatform.workflow.internal.definition.NodeType;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Выполняет SQL-запрос через JdbcTemplate.
 * Конфигурация: query (SQL), params (Map&lt;String, String&gt;: paramName → SpEL-выражение),
 *               outputKey (default "dbResult").
 */
@Component
class DatabaseNodeFactory implements WorkflowNodeFactory {

    private final JdbcTemplate jdbcTemplate;
    private final ExpressionParser parser = new SpelExpressionParser();

    DatabaseNodeFactory(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public NodeType supports() { return NodeType.DATABASE; }

    @Override
    public NodeAction create(NodeDefinition def, UUID tenantId) {
        String query = def.configString("query");
        String outputKey = def.configString("outputKey", "dbResult");
        @SuppressWarnings("unchecked")
        Map<String, String> paramExpressions = def.config() != null
                ? (Map<String, String>) def.config().getOrDefault("params", Map.of())
                : Map.of();

        return state -> {
            StandardEvaluationContext evalCtx = new StandardEvaluationContext();
            evalCtx.setVariable("state", state.data());

            Object[] params = paramExpressions.values().stream()
                    .map(expr -> parser.parseExpression(expr).getValue(evalCtx))
                    .toArray();

            Object result;
            if (query.trim().toUpperCase().startsWith("SELECT")) {
                List<Map<String, Object>> rows = jdbcTemplate.queryForList(query, params);
                result = rows;
            } else {
                result = jdbcTemplate.update(query, params);
            }
            return Map.of(outputKey, result);
        };
    }
}
