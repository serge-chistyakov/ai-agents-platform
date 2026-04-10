-- Инициализация расширений PostgreSQL
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS "vector";
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- Включаем функцию для RLS (вызывается из Hibernate/JDBC при каждом запросе)
-- Пример использования: SELECT set_config('app.current_tenant', '<uuid>', true);
