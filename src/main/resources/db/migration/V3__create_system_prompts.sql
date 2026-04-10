-- V3: Системные промпты с версионированием

CREATE TABLE system_prompts (
    id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   UUID         NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    agent_id    UUID         NOT NULL REFERENCES agents(id) ON DELETE CASCADE,
    name        VARCHAR(255) NOT NULL,
    content     TEXT         NOT NULL,
    version     INT          NOT NULL DEFAULT 1,
    is_active   BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by  UUID,
    UNIQUE (agent_id, version)
);

CREATE INDEX idx_system_prompts_tenant ON system_prompts (tenant_id);
CREATE INDEX idx_system_prompts_agent ON system_prompts (agent_id);

-- Добавляем FK из agents на system_prompts
ALTER TABLE agents
    ADD CONSTRAINT fk_agents_system_prompt
    FOREIGN KEY (system_prompt_id) REFERENCES system_prompts(id);

-- RLS
ALTER TABLE system_prompts ENABLE ROW LEVEL SECURITY;
CREATE POLICY system_prompts_tenant_isolation ON system_prompts
    USING (tenant_id = current_setting('app.current_tenant', true)::UUID);
