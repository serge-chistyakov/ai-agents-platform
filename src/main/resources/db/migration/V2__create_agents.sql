-- V2: Провайдеры моделей и агенты

CREATE TABLE model_providers (
    id                  UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id           UUID         NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    name                VARCHAR(100) NOT NULL,
    type                VARCHAR(50)  NOT NULL,  -- OPENAI, ANTHROPIC, DASHSCOPE, OLLAMA
    base_url            VARCHAR(500),
    api_key_encrypted   VARCHAR(1000),
    default_model       VARCHAR(100),
    is_active           BOOLEAN      NOT NULL DEFAULT TRUE,
    config              JSONB        NOT NULL DEFAULT '{}',
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_model_providers_tenant ON model_providers (tenant_id);

CREATE TABLE agents (
    id                  UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id           UUID         NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    name                VARCHAR(255) NOT NULL,
    description         TEXT,
    type                VARCHAR(30)  NOT NULL DEFAULT 'CHATBOT',  -- CHATBOT, WORKFLOW, REACT_AGENT
    model_provider_id   UUID         REFERENCES model_providers(id),
    model_name          VARCHAR(100),
    model_options       JSONB        NOT NULL DEFAULT '{}',
    system_prompt_id    UUID,        -- FK добавим в V3
    rag_enabled         BOOLEAN      NOT NULL DEFAULT FALSE,
    knowledge_base_id   UUID,        -- FK добавим в Phase 2
    workflow_id         UUID,        -- FK добавим в Phase 3
    is_active           BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_agents_tenant ON agents (tenant_id);
CREATE INDEX idx_agents_provider ON agents (model_provider_id);

-- RLS
ALTER TABLE model_providers ENABLE ROW LEVEL SECURITY;
CREATE POLICY model_providers_tenant_isolation ON model_providers
    USING (tenant_id = current_setting('app.current_tenant', true)::UUID);

ALTER TABLE agents ENABLE ROW LEVEL SECURITY;
CREATE POLICY agents_tenant_isolation ON agents
    USING (tenant_id = current_setting('app.current_tenant', true)::UUID);
