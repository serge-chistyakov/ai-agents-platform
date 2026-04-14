package com.example.aiplatform.workflow.internal.node;

import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.example.aiplatform.tools.api.ToolFacade;
import com.example.aiplatform.workflow.internal.definition.NodeDefinition;
import com.example.aiplatform.workflow.internal.definition.NodeType;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Вызывает конкретный инструмент агента напрямую (без LLM-маршрутизации).
 * Конфигурация: agentId (UUID), toolName, inputKey (default "input"), outputKey (default "toolResult").
 */
@Component
class ToolCallingNodeFactory implements WorkflowNodeFactory {

    private final ToolFacade toolFacade;
    private final ObjectMapper objectMapper;

    ToolCallingNodeFactory(ToolFacade toolFacade, ObjectMapper objectMapper) {
        this.toolFacade = toolFacade;
        this.objectMapper = objectMapper;
    }

    @Override
    public NodeType supports() { return NodeType.TOOL_CALLING; }

    @Override
    public NodeAction create(NodeDefinition def, UUID tenantId) {
        UUID agentId = UUID.fromString(def.configString("agentId"));
        String toolName = def.configString("toolName");
        String inputKey = def.configString("inputKey", "input");
        String outputKey = def.configString("outputKey", "toolResult");

        return state -> {
            List<ToolCallback> tools = toolFacade.getToolsForAgent(agentId, tenantId);
            ToolCallback tool = tools.stream()
                    .filter(t -> t.getToolDefinition().name().equals(toolName))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Tool '" + toolName + "' not found for agent " + agentId));

            Object inputValue = state.data().getOrDefault(inputKey, "");
            String jsonInput = inputValue instanceof String s
                    ? objectMapper.writeValueAsString(Map.of("input", s))
                    : objectMapper.writeValueAsString(inputValue);

            String result = tool.call(jsonInput);
            return Map.of(outputKey, result);
        };
    }
}
