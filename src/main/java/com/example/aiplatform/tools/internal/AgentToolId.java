package com.example.aiplatform.tools.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class AgentToolId implements Serializable {

    @Column(name = "agent_id")
    private UUID agentId;

    @Column(name = "tool_id")
    private UUID toolId;

    protected AgentToolId() {}

    public AgentToolId(UUID agentId, UUID toolId) {
        this.agentId = agentId;
        this.toolId = toolId;
    }

    public UUID getAgentId() { return agentId; }
    public UUID getToolId() { return toolId; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AgentToolId other)) return false;
        return Objects.equals(agentId, other.agentId) && Objects.equals(toolId, other.toolId);
    }

    @Override
    public int hashCode() { return Objects.hash(agentId, toolId); }
}
