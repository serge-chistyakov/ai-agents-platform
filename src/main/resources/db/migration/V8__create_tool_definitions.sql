-- V8: Tool Definitions и привязка инструментов к агентам

CREATE TABLE tool_definitions (
    id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   UUID         NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    name        VARCHAR(100) NOT NULL,
    description TEXT         NOT NULL,
    type        VARCHAR(50)  NOT NULL,  -- HTTP_API, MCP, FUNCTION
    definition  JSONB        NOT NULL DEFAULT '{}',
    is_active   BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    UNIQUE (tenant_id, name)
);

CREATE INDEX idx_tool_definitions_tenant ON tool_definitions (tenant_id);

ALTER TABLE tool_definitions ENABLE ROW LEVEL SECURITY;
CREATE POLICY tool_definitions_tenant_isolation ON tool_definitions
    USING (
        current_setting('app.current_tenant', true) IS NOT NULL
        AND current_setting('app.current_tenant', true) != ''
        AND tenant_id = current_setting('app.current_tenant', true)::UUID
    );

-- Привязка инструментов к агентам (many-to-many)
CREATE TABLE agent_tools (
    agent_id  UUID NOT NULL REFERENCES agents(id) ON DELETE CASCADE,
    tool_id   UUID NOT NULL REFERENCES tool_definitions(id) ON DELETE CASCADE,
    PRIMARY KEY (agent_id, tool_id)
);

CREATE INDEX idx_agent_tools_agent ON agent_tools (agent_id);

GRANT SELECT, INSERT, UPDATE, DELETE ON tool_definitions TO app_role;
GRANT SELECT, INSERT, UPDATE, DELETE ON agent_tools TO app_role;
