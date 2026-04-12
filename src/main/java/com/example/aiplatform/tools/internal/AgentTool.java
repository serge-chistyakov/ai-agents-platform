package com.example.aiplatform.tools.internal;

import jakarta.persistence.*;

/**
 * Связь агента с инструментом (many-to-many).
 * Хранит agent_id как UUID (не FK-объект, чтобы не нарушать модульные границы).
 */
@Entity
@Table(name = "agent_tools")
public class AgentTool {

    @EmbeddedId
    private AgentToolId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("toolId")
    @JoinColumn(name = "tool_id")
    private ToolDef tool;

    protected AgentTool() {}

    public AgentTool(AgentToolId id, ToolDef tool) {
        this.id = id;
        this.tool = tool;
    }

    public AgentToolId getId() { return id; }
    public ToolDef getTool() { return tool; }
}
