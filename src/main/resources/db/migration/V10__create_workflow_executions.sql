-- V10: Workflow executions and per-node audit logs
CREATE TABLE IF NOT EXISTS workflow_executions (
    id             UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    workflow_id    UUID         NOT NULL REFERENCES workflows(id) ON DELETE CASCADE,
    tenant_id      UUID         NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    status         VARCHAR(50)  NOT NULL DEFAULT 'RUNNING',
    input          JSONB        NOT NULL DEFAULT '{}',
    output         JSONB,
    state_snapshot JSONB,
    paused_at_node VARCHAR(255),
    error_message  TEXT,
    started_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    completed_at   TIMESTAMPTZ
);

ALTER TABLE workflow_executions ENABLE ROW LEVEL SECURITY;

CREATE POLICY workflow_executions_tenant_isolation ON workflow_executions
    USING (tenant_id = current_setting('app.current_tenant', true)::UUID);

CREATE TABLE IF NOT EXISTS workflow_node_logs (
    id            UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    execution_id  UUID         NOT NULL REFERENCES workflow_executions(id) ON DELETE CASCADE,
    node_id       VARCHAR(255) NOT NULL,
    node_type     VARCHAR(100) NOT NULL,
    status        VARCHAR(50)  NOT NULL,
    input_state   JSONB,
    output_state  JSONB,
    error_message TEXT,
    started_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    completed_at  TIMESTAMPTZ,
    duration_ms   BIGINT
);

CREATE INDEX idx_workflow_executions_workflow_id ON workflow_executions(workflow_id);
CREATE INDEX idx_workflow_executions_tenant_id   ON workflow_executions(tenant_id);
CREATE INDEX idx_workflow_node_logs_execution_id ON workflow_node_logs(execution_id);
