-- V6: Knowledge Bases и документы для RAG

CREATE TABLE knowledge_bases (
    id              UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       UUID         NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    name            VARCHAR(255) NOT NULL,
    description     TEXT,
    embedding_model VARCHAR(100) NOT NULL DEFAULT 'text-embedding-3-small',
    is_active       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_knowledge_bases_tenant ON knowledge_bases (tenant_id);

ALTER TABLE knowledge_bases ENABLE ROW LEVEL SECURITY;
CREATE POLICY knowledge_bases_tenant_isolation ON knowledge_bases
    USING (
        current_setting('app.current_tenant', true) IS NOT NULL
        AND current_setting('app.current_tenant', true) != ''
        AND tenant_id = current_setting('app.current_tenant', true)::UUID
    );

CREATE TABLE kb_documents (
    id              UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       UUID         NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    kb_id           UUID         NOT NULL REFERENCES knowledge_bases(id) ON DELETE CASCADE,
    name            VARCHAR(255) NOT NULL,
    content_type    VARCHAR(100) NOT NULL DEFAULT 'text/plain',
    file_size       BIGINT,
    status          VARCHAR(50)  NOT NULL DEFAULT 'PENDING',  -- PENDING, PROCESSING, INDEXED, FAILED
    error_message   TEXT,
    chunk_count     INT,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_kb_documents_tenant ON kb_documents (tenant_id);
CREATE INDEX idx_kb_documents_kb ON kb_documents (kb_id);
CREATE INDEX idx_kb_documents_status ON kb_documents (status);

ALTER TABLE kb_documents ENABLE ROW LEVEL SECURITY;
CREATE POLICY kb_documents_tenant_isolation ON kb_documents
    USING (
        current_setting('app.current_tenant', true) IS NOT NULL
        AND current_setting('app.current_tenant', true) != ''
        AND tenant_id = current_setting('app.current_tenant', true)::UUID
    );

-- Добавляем FK для agents.knowledge_base_id
ALTER TABLE agents
    ADD CONSTRAINT fk_agents_knowledge_base
    FOREIGN KEY (knowledge_base_id) REFERENCES knowledge_bases(id);

-- Гранты для пользователя приложения
GRANT SELECT, INSERT, UPDATE, DELETE ON knowledge_bases TO app_role;
GRANT SELECT, INSERT, UPDATE, DELETE ON kb_documents TO app_role;
