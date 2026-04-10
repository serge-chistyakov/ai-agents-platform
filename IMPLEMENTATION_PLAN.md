# План реализации AI Agent Microservice Platform

Основан на спецификации `AI_Agent_Platform_Specification (1).md`.

---

## Этап 1: Foundation — Инфраструктура и базовый Chat API (2–3 недели)

### 1.1 Инициализация проекта

- [x] Создать Gradle-проект (Kotlin DSL) с Java 17
- [x] Подключить Spring Boot 3.5.x + Spring Modulith 1.3.x
- [x] Настроить структуру пакетов: `chat`, `rag`, `workflow`, `tools`, `agent`, `tenant`, `shared`
- [x] Добавить `package-info.java` в каждый модуль
- [x] Написать тест верификации модульных границ: `ApplicationModules.of(...).verify()`
- [x] Добавить зависимости из `build.gradle.kts` (Spring AI, pgvector, Kafka, Caffeine, Flyway)

### 1.2 Инфраструктура для разработки

- [x] Создать `docker-compose.yml`: PostgreSQL 16 (pgvector/pgvector:pg16) + Kafka KRaft
- [x] Убедиться, что Kafka работает в режиме KRaft (без ZooKeeper, `CLUSTER_ID` задан)
- [x] Создать `sql/init.sql` для инициализации расширений: `CREATE EXTENSION IF NOT EXISTS vector`
- [x] Настроить `application-dev.yml`: `APP_TENANT_MODE=single`, datasource, kafka bootstrap

### 1.3 Миграции БД (Flyway)

- [x] `V1__create_tenants.sql` — таблица `tenants`, `tenant_users`
- [x] `V2__create_agents.sql` — таблица `model_providers`, `agents`
- [x] `V3__create_system_prompts.sql` — таблица `system_prompts`
- [x] `V4__create_conversations.sql` — таблица `conversations` + RLS-политики
- [x] `V5__enable_rls.sql` — включить RLS для всех tenant-таблиц

### 1.4 Мультитенантность (модуль `tenant`)

- [x] Реализовать `TenantContext` (ThreadLocal)
- [x] Реализовать `SingleTenantFilter` (`@ConditionalOnProperty(name="app.tenant.mode", havingValue="single")`)
- [x] Реализовать `MultiTenantFilter` (`@ConditionalOnProperty(..., havingValue="multi")`)
- [x] Реализовать `SingleTenantInitializer` — создать дефолтный тенант при старте
- [x] Настроить Spring Security: `permitAll()` для single-tenant, JWT-фильтр для multi-tenant
- [x] Реализовать Hibernate-фильтр `tenantFilter` на entity `Agent`, `Conversation` и т.д.

### 1.5 Model Registry и Chat API (модули `agent`, `chat`)

- [x] Реализовать `ModelProvider` entity + `ModelProviderRepository`
- [x] Реализовать `Agent` entity + `AgentRepository`
- [x] Реализовать `ChatModelRegistry` с поддержкой: OpenAI, Anthropic, DashScope, Ollama
- [x] Реализовать шифрование API-ключей (AES-256): `EncryptionService`
- [x] Настроить Caffeine cache (`CacheConfig`): кэши `chatModels`, `agentConfig`, `agentTools`; TTL 2 мин
- [x] Реализовать `ChatService` с `ChatClient` + `MessageChatMemoryAdvisor`
- [x] Подключить `JdbcChatMemoryRepository` (`spring.ai.chat.memory.repository.jdbc.initialize-schema=always`)
- [x] Реализовать REST-контроллер:
  - `POST /api/v1/chat/completions` — синхронный
  - `POST /api/v1/chat/completions/stream` — SSE-стрим
  - `GET/DELETE /api/v1/conversations/{id}`
- [x] Реализовать CRUD для `model-providers` и `agents` (endpoints из UC6)

### 1.6 Инвалидация кэша

- [x] Реализовать `AgentConfigUpdatedEvent` (Spring Application Event)
- [x] Реализовать `CacheInvalidationListener` — локальная инвалидация через `@EventListener`
- [x] Реализовать `CacheInvalidationEvent` в Kafka-топике `cache.invalidation` (для кросс-инстансной инвалидации)

---

## Этап 2: RAG и Tools (2–3 недели)

### 2.1 Миграции БД

- [ ] `V6__create_knowledge_bases.sql` — таблицы `knowledge_bases`, `kb_documents`
- [ ] `V7__create_vector_store.sql` — таблица `vector_store` с `vector(1536)` + `ivfflat` индекс
- [ ] `V8__create_tool_definitions.sql` — таблицы `tool_definitions`, `agent_tools`

### 2.2 RAG: Ingestion Pipeline (модуль `rag`)

- [ ] Реализовать `KnowledgeBase` entity + CRUD API (`/api/v1/knowledge-bases`)
- [ ] Реализовать `KbDocument` entity + `DocumentIngestionService`
  - Сохранение файла (локально или object storage)
  - Создание записи в БД со статусом `PENDING`
  - Публикация события в Kafka-топик `rag.ingest`
- [ ] Реализовать Kafka consumer (`@KafkaListener(topics="rag.ingest", groupId="rag-indexer")`)
  - Чтение документа (PDF, DOCX, TXT, MD) через Spring AI `DocumentReaders`
  - Chunking через `TokenTextSplitter`
  - Embedding через LLM-провайдер
  - Сохранение в pgvector с метаданными: `tenant_id`, `kb_id`, `doc_id`
  - Обновление статуса документа: `PROCESSING` → `INDEXED` / `FAILED`
- [ ] Реализовать `TenantAwareVectorStore` — враппер над `PgVectorStore` с фильтрацией по `tenant_id` + `kb_id`
- [ ] API endpoints: `POST/GET/DELETE /api/v1/knowledge-bases/{id}/documents`, `POST .../query`

### 2.3 RAG: Retrieval

- [ ] Интегрировать `QuestionAnswerAdvisor` в `ChatService` (если у агента `rag_enabled=true`)
- [ ] Прокидывать `knowledge_base_id` в метаданные поиска через `TenantAwareVectorStore`

### 2.4 Tools (модуль `tools`)

- [ ] Реализовать `ToolDefinition` entity + `ToolDefinitionRepository`
- [ ] Реализовать `McpClientManager`:
  - Читает `app.mcp.servers` из `application.yaml`
  - При старте инициализирует `McpSyncClient` для enabled-серверов (SSE / Streamable HTTP)
- [ ] Реализовать `DynamicToolRegistry`:
  - Резолвит `ToolCallback` по агенту (FUNCTION, HTTP_API, MCP)
  - Кэшируется в Caffeine (`agentTools`, TTL 2 мин)
- [ ] API endpoints: CRUD `/api/v1/tools`, привязка к агенту `/api/v1/agents/{id}/tools`
- [ ] API endpoints: `GET /api/v1/mcp/servers`, `GET /api/v1/mcp/servers/{name}/tools`
- [ ] Реализовать `HttpApiToolCallback` для type=`HTTP_API`
- [ ] Интегрировать `DynamicToolRegistry` в `ChatService` (`.defaultTools(agent.getTools())`)

---

## Этап 3: Workflow Engine (3–4 недели)

### 3.1 Миграции БД

- [ ] `V9__create_workflows.sql` — таблица `workflows` (с полем `definition JSONB`, `version INT`)
- [ ] `V10__create_workflow_executions.sql` — `workflow_executions` + `workflow_node_logs`

### 3.2 Workflow Definition (модуль `workflow`)

- [ ] Реализовать `WorkflowDefinition` — Java-модель (десериализация из JSON)
- [ ] Реализовать `Workflow` entity + CRUD API (`/api/v1/workflows`)
- [ ] Реализовать валидацию JSON-схемы воркфлоу при сохранении

### 3.3 Node Factories

Реализовать `NodeFactory` и `NodeAction` для каждого типа узла:

**Детерминированные:**
- [ ] `HttpCallNodeFactory` — вызов внешнего REST API с шаблонизацией тела (`${var}`)
- [ ] `TransformNodeFactory` — трансформация через JQ/JSONPath
- [ ] `ConditionalNodeFactory` — if/else по условию из state
- [ ] `ValidatorNodeFactory` — валидация по JSON Schema
- [ ] `KafkaPublishNodeFactory` — публикация события в Kafka
- [ ] `DatabaseNodeFactory` — SQL-запрос
- [ ] `MergeNodeFactory` — слияние результатов
- [ ] `DelayNodeFactory` — задержка/таймер

**Недетерминированные:**
- [ ] `LlmNodeFactory` — вызов LLM через `ChatModelRegistry`
- [ ] `ClassifierNodeFactory` — классификация на категории (`QuestionClassifierNode`)
- [ ] `RagNodeFactory` — RAG-поиск + генерация через `TenantAwareVectorStore`
- [ ] `AgentNodeFactory` — вызов вложенного агента
- [ ] `ToolCallingNodeFactory` — вызов инструмента через LLM
- [ ] `HumanFeedbackNodeFactory` — приостановка и ожидание ввода

### 3.4 WorkflowEngine

- [ ] Реализовать `WorkflowEngine`:
  - `buildGraph(WorkflowDefinition, tenantId)` — маппинг JSON → `StateGraph` (Spring AI Alibaba Graph)
  - `execute(workflowId, input, tenantId)` — запуск с `OverAllState`
  - Поддержка `CONDITIONAL` рёбер через `WorkflowEdgeAction`
- [ ] Сохранять `WorkflowExecution` в БД перед запуском (статус `RUNNING`)
- [ ] Логировать каждый шаг выполнения в `workflow_node_logs`
- [ ] Сохранять `state_snapshot` в БД после каждого узла (для возобновления)
- [ ] Обновлять статус: `RUNNING` → `COMPLETED` / `FAILED` / `PAUSED`

### 3.5 Human-in-the-loop

- [ ] `HumanFeedbackNode` при выполнении: сохраняет state snapshot, ставит статус `PAUSED`, возвращает `execution_id`
- [ ] `POST /api/v1/workflows/executions/{eid}/resume` — принять ввод, восстановить state, продолжить

### 3.6 Execution API

- [ ] `POST /api/v1/workflows/{id}/execute` — запустить воркфлоу
- [ ] `GET /api/v1/workflows/{id}/executions` — список запусков
- [ ] `GET /api/v1/workflows/executions/{eid}` — статус + логи конкретного запуска

---

## Этап 4: Studio, Промпты и Observability (2–3 недели)

### 4.1 System Prompt Management

- [ ] Реализовать `SystemPrompt` entity + `SystemPromptRepository`
- [ ] CRUD API с версионированием: при обновлении создаётся новая версия (`version++`), старая остаётся
- [ ] Переключение активного промпта (поле `is_active`)
- [ ] Опциональная интеграция с Nacos для динамических обновлений без редеплоя

### 4.2 Spring AI Alibaba Admin

- [ ] Подключить `spring-ai-alibaba-admin` как подмодуль или через зависимость
- [ ] Настроить REST API, к которому Admin подключается
- [ ] Верифицировать работу визуального редактора воркфлоу
- [ ] Если Admin недостаточен — реализовать React + React Flow (drag-and-drop редактор)

### 4.3 Observability

- [ ] Подключить Spring AI Alibaba ARMS Observation → OpenTelemetry
- [ ] Настроить экспорт трейсов в Jaeger / Grafana Tempo
- [ ] Настроить Micrometer → Prometheus метрики:
  - `llm.request.duration` (гистограмма)
  - `llm.tokens.total` (counter: prompt + completion)
  - `workflow.execution.duration`
  - `rag.retrieval.latency`
- [ ] Настроить структурированное логирование (JSON через Logback): поля `tenant_id`, `conversation_id`, `trace_id`

### 4.4 API Documentation

- [ ] Подключить springdoc-openapi
- [ ] Аннотировать все контроллеры `@Operation`, `@Parameter`, `@ApiResponse`
- [ ] Экспортировать OpenAPI spec → `openapi.json`

### 4.5 Rate Limiting и квоты

- [ ] Rate limiting на уровне API Gateway (per-tenant, per-user)
- [ ] Реализовать счётчики токенов LLM (ежедневные/ежемесячные квоты по плану тенанта)
- [ ] Эндпоинт для просмотра текущего использования

### 4.6 Тесты

- [ ] Modulith Architecture Tests (`ApplicationModules.verify()`)
- [ ] Integration tests для Chat API (TestContainers: PostgreSQL + Kafka)
- [ ] Integration tests для RAG pipeline (загрузка → индексация → поиск)
- [ ] Integration tests для Workflow Engine (полный граф, conditional edges, human-in-the-loop)
- [ ] Contract tests для всех REST endpoints

---

## Этап 5: Production Hardening (1–2 недели)

### 5.1 Kubernetes манифесты

- [ ] `deployment.yaml` — `replicas: 3`, ресурсы (500m/1Gi → 2cpu/4Gi), health probes
- [ ] `hpa.yaml` — HPA: min 2, max 20 реплик, target CPU 70%
- [ ] `service.yaml` + `ingress.yaml` (sticky session для SSE-соединений)
- [ ] `configmap.yaml`, `secret.yaml` (для API-ключей)
- [ ] Helm chart с `values.yaml` для разных окружений

### 5.2 Надёжность

- [ ] Circuit breakers для всех LLM-вызовов (Resilience4j): `@CircuitBreaker`, `@Retry`, `@TimeLimiter`
- [ ] Graceful shutdown: дождаться завершения Kafka consumer batch и активных SSE-соединений
- [ ] Dead Letter Queue (DLQ) для Kafka-топиков `rag.ingest` и `cache.invalidation`
- [ ] Retry-логика для Kafka consumers с exponential backoff

### 5.3 Безопасность

- [ ] Security audit: проверить все RLS-политики, убедиться, что `tenant_id` не обходится
- [ ] Проверить шифрование API-ключей (AES-256): ключ хранится в Kubernetes Secret / Vault
- [ ] TLS для всех межсервисных коммуникаций
- [ ] OWASP Top 10 проверка: SQL injection, XSS, SSRF (для HttpCallNode)

### 5.4 Производительность

- [ ] Load testing с k6 / Gatling: Chat API, RAG pipeline, Workflow execution
- [ ] Профилирование: pgvector `ivfflat` индекс (tuning `lists`), connection pool (HikariCP)
- [ ] Проверить, что Caffeine TTL 2 мин достаточен; при необходимости настроить Kafka-инвалидацию

### 5.5 Мониторинг и backup

- [ ] Grafana dashboards: LLM latency, token usage, workflow success rate, error rate
- [ ] Alertmanager alerts: error rate > 5%, LLM latency P99 > 10s, Kafka consumer lag
- [ ] Backup strategy для PostgreSQL: pg_dump / Barman, ежедневные снапшоты
- [ ] Restore runbook

---

## Порядок зависимостей между этапами

```
Этап 1 (Foundation)
    ↓
Этап 2 (RAG + Tools)  ←→  параллельно, если есть 2 команды
    ↓
Этап 3 (Workflows)         (зависит от Tools и RAG)
    ↓
Этап 4 (Studio + Polish)
    ↓
Этап 5 (Production)
```

- **Этап 1** — блокирующий: всё строится на tenant isolation и Chat API
- **Этап 2** — RAG и Tools можно разрабатывать параллельно внутри этапа
- **Этап 3** — зависит от Tools (AgentNode, ToolCallingNode) и RAG (RagNode)
- **Этапы 4–5** — не зависят от 2 и 3, можно начинать observability и security параллельно с этапом 3

---

## Kafka-топики

| Топик | Продюсер | Консюмер | Назначение |
|-------|----------|----------|------------|
| `rag.ingest` | `DocumentIngestionService` | `RagIndexer` (group: `rag-indexer`) | Асинхронная индексация документов |
| `cache.invalidation` | `AgentConfigService` | `CacheInvalidationListener` (group: random uuid per instance) | Кросс-инстансная инвалидация Caffeine |
| `workflow.events` | `WorkflowEngine` | `WorkflowEventProcessor` | Персистентные события Modulith |

---

## Ключевые риски и митигация

| Риск | Митигация |
|------|-----------|
| Modulith-тест не проходит из-за нарушения границ | Запускать `verify()` в CI на каждый PR |
| RLS не применяется в async-потоках (Kafka consumers) | Явно устанавливать `TenantContext` в начале consumer-метода |
| SSE-стрим обрывается при перебалансировке pods | Настроить sticky session на Ingress-уровне |
| pgvector `ivfflat` требует `VACUUM` после bulk insert | Добавить `ANALYZE` + `VACUUM` после индексации batch |
| API-ключ LLM утекает в логи | Маскировать `apiKey` в Logback pattern и Spring Actuator |
