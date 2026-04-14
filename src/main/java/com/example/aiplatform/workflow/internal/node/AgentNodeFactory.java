package com.example.aiplatform.workflow.internal.node;

import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.alibaba.cloud.ai.graph.agent.Builder;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.example.aiplatform.agent.api.AgentFacade;
import com.example.aiplatform.agent.api.AgentView;
import com.example.aiplatform.tools.api.ToolFacade;
import com.example.aiplatform.workflow.internal.definition.NodeDefinition;
import com.example.aiplatform.workflow.internal.definition.NodeType;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Вызывает агента платформы как вложенный узел воркфлоу через {@link ReactAgent}.
 *
 * <p>В отличие от {@code LlmNodeFactory}, который делает один LLM-вызов, этот узел
 * запускает полноценный ReAct-цикл: агент может вызывать инструменты итеративно,
 * пока не получит финальный ответ.
 *
 * <p>Конфигурация: {@code agentId} (UUID), {@code inputKey} (default "input"),
 * {@code outputKey} (default "agentResponse").
 */
@Component
class AgentNodeFactory implements WorkflowNodeFactory {

    private final AgentFacade agentFacade;
    private final ToolFacade toolFacade;

    AgentNodeFactory(AgentFacade agentFacade, ToolFacade toolFacade) {
        this.agentFacade = agentFacade;
        this.toolFacade = toolFacade;
    }

    @Override
    public NodeType supports() { return NodeType.AGENT; }

    @Override
    public NodeAction create(NodeDefinition def, UUID tenantId) {
        UUID agentId = UUID.fromString(def.configString("agentId"));
        String inputKey = def.configString("inputKey", "input");
        String outputKey = def.configString("outputKey", "agentResponse");

        return state -> {
            String message = state.data().getOrDefault(inputKey, "").toString();

            AgentView view = agentFacade.getAgentView(agentId, tenantId);
            List<ToolCallback> tools = toolFacade.getToolsForAgent(agentId, tenantId);

            Builder builder = ReactAgent.builder()
                    .model(view.chatModel())
                    .tools(tools);
            if (view.systemPromptContent() != null) {
                builder.systemPrompt(view.systemPromptContent());
            }
            ReactAgent agent = builder.build();

            AssistantMessage response = agent.call(message);
            return Map.of(outputKey, response.getText() != null ? response.getText() : "");
        };
    }
}
