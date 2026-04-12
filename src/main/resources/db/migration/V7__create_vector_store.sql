-- V7: Vector Store для RAG (pgvector)
-- Spring AI PgVectorStore использует эту таблицу для хранения эмбеддингов.
-- tenant_id и kb_id хранятся в поле metadata (JSONB) для фильтрации.

-- metadata тип JSONB (не JSON) для поддержки GIN-индекса и фильтрации Spring AI
CREATE TABLE IF NOT EXISTS vector_store (
    id        UUID      PRIMARY KEY DEFAULT gen_random_uuid(),
    content   TEXT,
    metadata  JSONB,
    embedding VECTOR(1536)
);

-- ivfflat индекс для приближённого поиска ближайших соседей
-- lists=100 подходит для ~1M векторов; после bulk insert рекомендуется VACUUM ANALYZE
CREATE INDEX IF NOT EXISTS vector_store_embedding_idx
    ON vector_store
    USING ivfflat (embedding vector_cosine_ops)
    WITH (lists = 100);

-- GIN индекс на metadata (JSONB) для фильтрации по tenant_id и kb_id
CREATE INDEX IF NOT EXISTS vector_store_metadata_idx
    ON vector_store
    USING GIN (metadata jsonb_path_ops);

GRANT SELECT, INSERT, UPDATE, DELETE ON vector_store TO app_role;
