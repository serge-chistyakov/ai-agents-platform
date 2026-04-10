-- V4: Диалоги (метаданные, chat memory создаётся Spring AI автоматически)

CREATE TABLE conversations (
    id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   UUID         NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    agent_id    UUID         NOT NULL REFERENCES agents(id) ON DELETE CASCADE,
    user_id     UUID,
    title       VARCHAR(500),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    metadata    JSONB        NOT NULL DEFAULT '{}'
);

CREATE INDEX idx_conversations_tenant ON conversations (tenant_id);
CREATE INDEX idx_conversations_agent ON conversations (agent_id);
CREATE INDEX idx_conversations_user ON conversations (user_id);

-- RLS
ALTER TABLE conversations ENABLE ROW LEVEL SECURITY;
CREATE POLICY conversations_tenant_isolation ON conversations
    USING (tenant_id = current_setting('app.current_tenant', true)::UUID);
