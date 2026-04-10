-- V5: Настройка RLS — BYPASSRLS для служебного пользователя
-- и политики обхода для системных операций (Flyway, health checks)

-- Создаём роль приложения (если не существует — idempotent)
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'app_role') THEN
        CREATE ROLE app_role;
    END IF;
END
$$;

GRANT USAGE ON SCHEMA public TO app_role;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO app_role;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO app_role;

-- Политика для системных операций (используется при SET app.current_tenant = '')
-- Когда current_setting вернёт пустую строку — попытка приведения к UUID завершится
-- ошибкой. Поэтому используем COALESCE и проверяем явно.

-- Обновляем политики, чтобы корректно работали при отсутствии tenant контекста:
DROP POLICY IF EXISTS tenant_self_access ON tenants;
CREATE POLICY tenant_self_access ON tenants
    USING (
        current_setting('app.current_tenant', true) IS NOT NULL
        AND current_setting('app.current_tenant', true) != ''
        AND id = current_setting('app.current_tenant', true)::UUID
    );

DROP POLICY IF EXISTS tenant_users_isolation ON tenant_users;
CREATE POLICY tenant_users_isolation ON tenant_users
    USING (
        current_setting('app.current_tenant', true) IS NOT NULL
        AND current_setting('app.current_tenant', true) != ''
        AND tenant_id = current_setting('app.current_tenant', true)::UUID
    );

DROP POLICY IF EXISTS model_providers_tenant_isolation ON model_providers;
CREATE POLICY model_providers_tenant_isolation ON model_providers
    USING (
        current_setting('app.current_tenant', true) IS NOT NULL
        AND current_setting('app.current_tenant', true) != ''
        AND tenant_id = current_setting('app.current_tenant', true)::UUID
    );

DROP POLICY IF EXISTS agents_tenant_isolation ON agents;
CREATE POLICY agents_tenant_isolation ON agents
    USING (
        current_setting('app.current_tenant', true) IS NOT NULL
        AND current_setting('app.current_tenant', true) != ''
        AND tenant_id = current_setting('app.current_tenant', true)::UUID
    );

DROP POLICY IF EXISTS system_prompts_tenant_isolation ON system_prompts;
CREATE POLICY system_prompts_tenant_isolation ON system_prompts
    USING (
        current_setting('app.current_tenant', true) IS NOT NULL
        AND current_setting('app.current_tenant', true) != ''
        AND tenant_id = current_setting('app.current_tenant', true)::UUID
    );

DROP POLICY IF EXISTS conversations_tenant_isolation ON conversations;
CREATE POLICY conversations_tenant_isolation ON conversations
    USING (
        current_setting('app.current_tenant', true) IS NOT NULL
        AND current_setting('app.current_tenant', true) != ''
        AND tenant_id = current_setting('app.current_tenant', true)::UUID
    );
