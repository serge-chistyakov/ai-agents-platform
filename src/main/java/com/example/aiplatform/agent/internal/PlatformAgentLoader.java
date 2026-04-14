package com.example.aiplatform.agent.internal;

import com.alibaba.cloud.ai.agent.studio.loader.AgentLoader;
import com.alibaba.cloud.ai.graph.agent.Builder;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.example.aiplatform.agent.api.AgentFacade;
import com.example.aiplatform.agent.api.AgentView;
import com.example.aiplatform.tools.api.ToolFacade;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Bridges the platform's agent registry to the {@code spring-ai-alibaba-studio} {@link AgentLoader}.
 *
 * <p>Exposes all active agents of the default tenant to the studio's chat UI
 * (served at {@code /chatui/}) and its REST runner endpoints ({@code /list-apps},
 * {@code /run_sse}, {@code /resume_sse}).
 *
 * <p>Each agent is materialised as a {@link ReactAgent} backed by the platform's
 * {@link AgentFacade} (ChatModel + system prompt) and {@link ToolFacade} (tool callbacks).
 */
@Component
class PlatformAgentLoader implements AgentLoader {

    /** Default tenant used by the studio UI (single-tenant mode). */
    private static final UUID DEFAULT_TENANT = UUID.fromString("00000000-0000-0000-0000-000000000001");

    private final AgentConfigService agentConfigService;
    private final AgentFacade agentFacade;
    private final ToolFacade toolFacade;

    PlatformAgentLoader(AgentConfigService agentConfigService,
                        AgentFacade agentFacade,
                        ToolFacade toolFacade) {
        this.agentConfigService = agentConfigService;
        this.agentFacade = agentFacade;
        this.toolFacade = toolFacade;
    }

    /** Returns the names of all active agents in the default tenant. */
    @Override
    public List<String> listAgents() {
        return agentConfigService.listAgents(DEFAULT_TENANT).stream()
                .map(Agent::getName)
                .toList();
    }

    /**
     * Creates a {@link ReactAgent} for the agent with the given name.
     *
     * <p>Each call returns a fresh instance so that independent studio sessions
     * do not share mutable state.
     *
     * @throws IllegalArgumentException if no active agent with this name exists
     */
    @Override
    public com.alibaba.cloud.ai.graph.agent.Agent loadAgent(String name) {
        Agent agent = agentConfigService.findByName(name, DEFAULT_TENANT);
        AgentView view = agentFacade.getAgentView(agent.getId(), DEFAULT_TENANT);
        List<ToolCallback> tools = toolFacade.getToolsForAgent(agent.getId(), DEFAULT_TENANT);

        Builder builder = ReactAgent.builder()
                .name(agent.getName())
                .model(view.chatModel())
                .tools(tools);
        if (view.systemPromptContent() != null) {
            builder.systemPrompt(view.systemPromptContent());
        }
        return builder.build();
    }
}
