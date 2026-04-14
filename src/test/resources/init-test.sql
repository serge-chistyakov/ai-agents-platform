-- Test container init: enable pgvector extension before Flyway migrations run
CREATE EXTENSION IF NOT EXISTS vector;
