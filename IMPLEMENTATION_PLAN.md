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

- [x] `V6__create_knowledge_bases.sql` — таблицы `knowledge_bases`, `kb_documents`
- [x] `V7__create_vector_store.sql` — таблица `vector_store` с `vector(1536)` + `ivfflat` индекс
- [x] `V8__create_tool_definitions.sql` — таблицы `tool_definitions`, `agent_tools`

### 2.2 RAG: Ingestion Pipeline (модуль `rag`)

- [x] Реализовать `KnowledgeBase` entity + CRUD API (`/api/v1/knowledge-bases`)
- [x] Реализовать `KbDocument` entity + `DocumentIngestionService`
  - Создание записи в БД со статусом `PENDING`
  - Публикация события в Kafka-топик `rag.ingest`
- [x] Реализовать Kafka consumer (`@KafkaListener(topics="rag.ingest", groupId="rag-indexer")`)
  - Chunking через `TokenTextSplitter` (512 токенов, overlap 64)
  - Embedding через OpenAI (`OpenAiEmbeddingModel`, настроен вручную)
  - Сохранение в pgvector с метаданными: `tenant_id`, `kb_id`, `doc_id`
  - Обновление статуса документа: `PROCESSING` → `INDEXED` / `FAILED`
- [x] Реализовать `TenantAwareVectorStore` — враппер над `PgVectorStore` с фильтрацией по `tenant_id` + `kb_id`
- [x] API endpoints: `POST/GET/DELETE /api/v1/knowledge-bases/{id}/documents`, `POST .../query`

### 2.3 RAG: Retrieval

- [x] Интегрировать `QuestionAnswerAdvisor` в `ChatService` (если у агента `rag_enabled=true`)
- [x] Прокидывать `knowledge_base_id` в метаданные поиска через `TenantAwareVectorStore`

### 2.4 Tools (модуль `tools`)

- [x] Реализовать `ToolDef` entity + `ToolDefRepository` (`@Table(name="tool_definitions")`)
- [x] Реализовать `McpClientManager`:
  - Читает `app.mcp.servers` из `application.yaml`
  - При старте инициализирует `McpSyncClient` для enabled-серверов (SSE)
- [x] Реализовать `DynamicToolRegistry`:
  - Резолвит `ToolCallback` по агенту (HTTP_API, MCP)
  - Кэшируется в Caffeine (`agentTools`, TTL 2 мин)
- [x] API endpoints: CRUD `/api/v1/tools`, привязка к агенту `/api/v1/agents/{id}/tools`
- [x] API endpoints: `GET /api/v1/mcp/servers`, `GET /api/v1/mcp/servers/{name}/tools`
- [x] Реализовать `HttpApiToolCallback` для type=`HTTP_API`
- [x] Интегрировать `DynamicToolRegistry` в `ChatService` (`.defaultToolCallbacks(...)`)

---

## Этап 3: Workflow Engine (3–4 недели)

### 3.1 Миграции БД

- [x] `V9__create_workflows.sql` — таблица `workflows` (с полем `definition JSONB`, `version INT`)
- [x] `V10__create_workflow_executions.sql` — `workflow_executions` + `workflow_node_logs`

### 3.2 Workflow Definition (модуль `workflow`)

- [x] Реализовать `WorkflowDefinition` — Java-модель (десериализация из JSON)
- [x] Реализовать `Workflow` entity + CRUD API (`/api/v1/workflows`)
- [x] Реализовать валидацию JSON-схемы воркфлоу при сохранении

### 3.3 Node Factories

Реализовать `NodeFactory` и `NodeAction` для каждого типа узла (все реализуют Alibaba `NodeAction`):

**Детерминированные:**
- [x] `HttpCallNodeFactory` — вызов внешнего REST API с шаблонизацией тела (`${var}`)
- [x] `TransformNodeFactory` — трансформация через SpEL
- [x] `ConditionalNodeFactory` — if/else по условию из state (SpEL)
- [x] `ValidatorNodeFactory` — валидация полей стейта по правилам
- [x] `KafkaPublishNodeFactory` — публикация события в Kafka
- [x] `DatabaseNodeFactory` — SQL-запрос
- [x] `MergeNodeFactory` — слияние результатов
- [x] `DelayNodeFactory` — задержка/таймер

**Недетерминированные:**
- [x] `LlmNodeFactory` — вызов LLM через `ChatFacade`
- [x] `ClassifierNodeFactory` — классификация на категории через LLM
- [x] `RagNodeFactory` — RAG-поиск через `TenantAwareVectorStore`
- [x] `AgentNodeFactory` — вызов вложенного агента через `ChatFacade`
- [x] `ToolCallingNodeFactory` — прямой вызов инструмента через `ToolFacade`
- [x] `HumanFeedbackNodeFactory` — приостановка и ожидание ввода

### 3.4 WorkflowEngine

- [x] Реализовать `WorkflowEngine`:
  - Итеративный обход графа по рёбрам (SpEL-условия)
  - Асинхронное выполнение через `@Async("workflowExecutor")`
  - Поддержка `CONDITIONAL` рёбер через SpEL-выражения
- [x] Сохранять `WorkflowExecution` в БД перед запуском (статус `RUNNING`)
- [x] Логировать каждый шаг выполнения в `workflow_node_logs`
- [x] Сохранять `state_snapshot` в БД при паузе (для возобновления)
- [x] Обновлять статус: `RUNNING` → `COMPLETED` / `FAILED` / `PAUSED`

### 3.5 Human-in-the-loop

- [x] `HumanFeedbackNode` при выполнении: сохраняет state snapshot, ставит статус `PAUSED`, возвращает `execution_id`
- [x] `POST /api/v1/workflows/executions/{eid}/resume` — принять ввод, восстановить state, продолжить

### 3.6 Execution API

- [x] `POST /api/v1/workflows/{id}/execute` — запустить воркфлоу
- [x] `GET /api/v1/workflows/{id}/executions` — список запусков
- [x] `GET /api/v1/workflows/executions/{eid}` — статус + логи конкретного запуска

### 3.7 Миграция на Spring AI Alibaba Graph Core ✅

Замена самописного движка на `spring-ai-alibaba-graph-core` (LangGraph-стиль):

**M1 — Зависимости** ✅
- [x] Добавить явную зависимость `spring-ai-alibaba-graph-core:1.1.2.0` в `build.gradle.kts`
- [x] Добавить `spring-ai-alibaba-agent-framework:1.1.2.0` (для M6)

**M2 — WorkflowGraphBuilder** ✅
- [x] Реализовать `WorkflowGraphBuilder` — конвертирует `WorkflowDefinition` → `CompiledGraph`
  - `graph.addNode(id, AsyncNodeAction.node_async(factory.create(def, tenantId)))`
  - `graph.addEdge(START, startNodeId)` — точка входа
  - Безусловные рёбра: `addEdge(from, to)` / `addEdge(from, List<String>)` для fan-out
  - Условные рёбра: `addConditionalEdges(from, edge_async(spelRouter), {targetId: targetId, "__default__": fallback})`
  - HUMAN_FEEDBACK-узлы → `CompileConfig.interruptsAfter(Collection<String>)`
  - `withLifecycleListener(NodeLoggingListener)` + `saverConfig(MemorySaver)`

**M3 — NodeAction migration** ✅
- [x] Изменить `WorkflowNodeFactory.create()` — возвращать Alibaba `NodeAction` вместо `WorkflowNodeAction`
- [x] Все 14 фабрик: `state ->` (без `ctx`), доступ через `state.data()`
- [x] Удалить `WorkflowNodeAction.java`, `NodeExecutionContext.java`
- [x] `HumanFeedbackNodeFactory`: вернуть `Map.of("__humanPrompt__", prompt)` вместо исключения
- [x] Удалить `HumanFeedbackException.java`

**M4 — WorkflowEngine rewrite** ✅
- [x] Переписать `WorkflowEngine` (~100 строк вместо 233):
  - `graph.stream(input, config).subscribeOn(Schedulers.boundedElastic())`
  - Определение завершения/паузы через `NodeOutput.isEND()` + `AtomicReference<NodeOutput>`
  - Resume: `RunnableConfig.builder().threadId(id).addStateUpdate(humanInput).resume().build()`
- [x] Удалить `@EnableAsync` + `ThreadPoolTaskExecutor` (заменён Reactor)

**M5 — Checkpoint & Logging** ✅
- [x] Реализовать `NodeLoggingListener implements GraphLifecycleListener` — per-node логирование
- [x] `WorkflowConfig`: `@Bean BaseCheckpointSaver` → `PostgresSaver` (DataSource injection, createTables=true)
  - Персистентность чекпоинтов между рестартами, поддержка multi-instance

**M6 — AI-агенты через framework** ✅
- [x] `AgentNodeFactory`: заменён на `ReactAgent.builder().model().systemPrompt().tools().build().call(message)`
  - Полноценный ReAct-цикл с поддержкой tool-calling
  - Инъекция `AgentFacade` (ChatModel + systemPrompt) и `ToolFacade` (ToolCallback list)
- [x] `ClassifierNodeFactory`: заменён на `ReactAgent` без инструментов с classification system prompt
  - Примечание: `LlmRoutingAgent` отсутствует в jar 1.1.2.0 — использован `ReactAgent`

**M7 — MermaidGenerator** ✅
- [x] `WorkflowGraphBuilder.buildStateGraph()` — новый метод без компиляции (для диаграмм)
- [x] `WorkflowService.getMermaidDiagram()` — вызывает `stateGraph.getGraph(GraphRepresentation.Type.MERMAID).content()`
- [x] `GET /api/v1/workflows/{id}/diagram` — новый endpoint, возвращает `{content: "...mermaid..."}`
- [x] Studio: `renderMermaidGraph(workflowId)` → API-вызов вместо ручной JS-генерации

---

## Этап 4: Studio, Промпты и Observability (2–3 недели)

### 4.1 System Prompt Management

- [x] Реализовать `SystemPrompt` entity + `SystemPromptRepository`
- [x] CRUD API с версионированием: при обновлении создаётся новая версия (`version++`), старая остаётся
- [x] Переключение активного промпта (`POST /prompts/{id}/activate`, поле `is_active`)
- [x] Интеграция с `ChatService`: активный промпт передаётся в `ChatClient.defaultSystem()`
- [ ] Опциональная интеграция с Nacos для динамических обновлений без редеплоя

### 4.2 Spring AI Alibaba Admin

- [x] Реализовать встроенную Studio UI (`/studio`) — single-page app на Vanilla JS + Bootstrap + Mermaid.js
  - Визуальный граф воркфлоу (Mermaid diagram с node типами и conditional edges)
  - Workflow CRUD + запуск и мониторинг executions + node logs
  - Управление System Prompts (версии, активация)
  - Список агентов с их конфигурацией
- [x] Визуальный drag-and-drop редактор воркфлоу на Drawflow (palette → canvas → config panel)
  - Поддержка всех 14 типов узлов, двусторонняя синхронизация с JSON
  - `workflowDefToDf()` / `dfToWorkflowDef()` — конвертация между форматами
- [x] CORS для `/api/**` — внешние инструменты (spring-ai-alibaba-admin, Postman) могут подключаться
- [x] Подключить `spring-ai-alibaba-studio` как embedded модуль (JAR содержит pre-built Next.js UI)
  - `implementation("com.alibaba.cloud.ai:spring-ai-alibaba-studio")` с exclusion для dashscope
  - `PlatformAgentLoader implements AgentLoader` в `agent.internal` — мост к нашим агентам
  - Конфликт имён бинов решён: `@RestController("platformAgentController")` на нашем `AgentController`
  - Редиректы `/chatui` → `/chatui/index.html` добавлены в `StudioConfig`
  - Эндпоинты: `GET /list-apps`, `POST /run_sse`, `POST /resume_sse`, `GET/POST/DELETE /apps/{app}/users/{u}/threads/**`
  - Chat UI доступен по адресу `http://localhost:8080/chatui/`
- [x] **M7:** Заменить ручную генерацию Mermaid на `StateGraph.getGraph(MERMAID)` из graph-core ✅

### 4.3 Observability + spring-ai-alibaba-admin

#### 4.3.1 OTLP Tracing (✅ реализовано)

- [x] Добавить зависимости: `micrometer-tracing-bridge-otel` + `opentelemetry-exporter-otlp`
- [x] Настроить `management.otlp.tracing.endpoint` (дефолт: `http://localhost:4318/v1/traces`)
- [x] 100% sampling в dev-профиле; 10% в production (через `OTEL_SAMPLING_PROBABILITY`)
- [x] `docker-compose.admin.yml` — инфраструктура admin-стека:
  - MySQL 8.4 (БД admin backend)
  - Elasticsearch 8.17 (хранилище трейсов/логов)
  - Nacos 2.4 (сервис-реестр, dynamic config)
  - Redis 7.4 (кэш admin backend)
  - RocketMQ 5.3.1 (async messaging)
  - Loongcollector 2.0.6 (OTLP receiver на :4317/:4318 → Elasticsearch)
  - Admin Backend / Frontend закомментированы (требуют сборки из исходников)
- [x] `config/loongcollector/ai-platform-pipeline.yaml` — пайплайн OTLP → ES

**Запуск admin-стека:**
```bash
docker compose -f docker-compose.yml -f docker-compose.admin.yml up -d
```

**Сборка admin UI из исходников (optional):**
```bash
git clone https://github.com/alibaba/spring-ai-alibaba-examples
cd spring-ai-alibaba-admin
docker build -t spring-ai-alibaba-admin-server ./server
docker build -t spring-ai-alibaba-admin-web    ./web
export ADMIN_SERVER_IMAGE=spring-ai-alibaba-admin-server:latest
export ADMIN_WEB_IMAGE=spring-ai-alibaba-admin-web:latest
docker compose -f docker-compose.yml -f docker-compose.admin.yml up -d admin-server admin-web
```

#### 4.3.2 Metrics & Logging (✅ реализовано)

- [x] Настроить Micrometer → Prometheus метрики:
  - `llm.request.duration` (Timer в `ChatService`, теги `model`, `agent_id`)
  - `llm.tokens.total` (Counter в `ChatService`, теги `type=prompt/completion`, `model`)
  - `workflow.execution.duration` (Timer в `WorkflowEngine`, тег `status`)
  - `rag.retrieval.latency` (Timer в `TenantAwareVectorStore`, тег `kb_id`)
- [x] Настроить структурированное JSON-логирование через `logback-spring.xml` + `logstash-logback-encoder:8.0`:
  - MDC-поля: `tenantId` (из `SingleTenantFilter`), `conversationId` (из `ChatService`)
  - traceId/spanId из `micrometer-tracing` (автоматически)
  - Профиль `test` — plain-text; `dev`/prod — JSON
- [x] Исключить Scala Jackson module из `spring-kafka-test` (предотвращает порчу JSONB-десериализации)

### 4.4 API Documentation

- [x] Подключить `springdoc-openapi-starter-webmvc-ui:2.8.6`
- [x] Аннотировать все контроллеры `@Tag`, `@Operation`
- [ ] Расширить аннотации `@Parameter`, `@ApiResponse` на всех endpoints
- [ ] Экспортировать OpenAPI spec → `openapi.json`

### 4.5 Rate Limiting и квоты

- [ ] Rate limiting на уровне API Gateway (per-tenant, per-user)
- [ ] Реализовать счётчики токенов LLM (ежедневные/ежемесячные квоты по плану тенанта)
- [ ] Эндпоинт для просмотра текущего использования

### 4.6 Тесты (✅ реализовано)

- [x] Modulith Architecture Tests (`ApplicationModules.verify()`) — `ModuleVerificationTest`
- [x] Integration tests для Chat API — `ChatApiIntegrationTest` (3 теста):
  - `chatReturnsAssistantMessage` — синхронный чат с WireMock-заглушкой OpenAI
  - `conversationIsCreatedAndListable` — создание и листинг разговоров
  - `continuingConversationSendsHistory` — продолжение диалога с историей
- [x] Integration tests для RAG pipeline — `RagPipelineIntegrationTest` (2 теста):
  - `ingestDocumentAndQueryReturnsResults` — загрузка → Kafka → индексация → поиск
  - `documentListReflectsIngestion` — листинг документов
- [x] Integration tests для Workflow Engine — `WorkflowEngineIntegrationTest` (3 теста):
  - `transformWorkflowCompletesWithOutputState` — TRANSFORM-узел со SpEL
  - `executionListShowsCreatedExecution` — список запусков воркфлоу
  - `mermaidDiagramEndpointReturnsMermaidContent` — генерация Mermaid-диаграммы
- [x] Инфраструктура тестов:
  - `AbstractIntegrationTest` — singleton TestContainers (pgvector:pg16 + Kafka), WireMock, HTTP/1.1 override
  - `Http11RestClientConfig` — форсирует HTTP/1.1 для Spring AI clients (обход WireMock RST_STREAM)
  - `application-test.yml` — `spring.ai.retry.max-attempts: 1`, zero OTLP sampling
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
| `MemorySaver` теряет чекпоинты при рестарте приложения | Заменить на `PostgresSaver` перед выходом в production (§3.7 M5) |
| `CompiledGraph` пересоздаётся при каждом запуске воркфлоу | Кэшировать `CompiledGraph` по `(workflowId, version)` в `WorkflowGraphBuilder` |
