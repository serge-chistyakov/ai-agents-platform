# Спецификация: AI Agent Microservice Platform

## 1. Обзор проекта

### 1.1 Назначение
Микросервис-платформа для построения, конфигурации и запуска AI-агентов с поддержкой диалогов, RAG, графовых воркфлоу, инструментов (tools/MCP) и горизонтального масштабирования.

### 1.2 Технологический стек

| Компонент | Технология | Версия |
|-----------|-----------|--------|
| Фреймворк | Spring Boot + Spring Modulith | 3.5.x / 1.3.x |
| AI-фреймворк | Spring AI + Spring AI Alibaba | 1.1.x / 1.1.2.x |
| Язык | Java | 17+ |
| БД (основная) | PostgreSQL | 16+ |
| Векторный стор | pgvector (расширение PostgreSQL) | 0.7+ |
| Брокер сообщений | Apache Kafka (KRaft) | 3.7+ |
| Кэш (in-process) | Caffeine | 3.x |
| Service Discovery | Nacos (опционально) | 3.x |
| API Gateway | Higress или Spring Cloud Gateway | — |
| Контейнеризация | Docker + Kubernetes | — |
| Сборка | Gradle (Kotlin DSL) | 8.x |

### 1.3 Ключевые принципы
- **Stateless-инстансы**: вся конфигурация и состояние — в PostgreSQL/Kafka, любой инстанс обрабатывает любой запрос.
- **Tenant isolation**: все данные привязаны к `tenant_id`, изоляция на уровне Row-Level Security в PostgreSQL. Поддерживается режим single-tenant для разработки.
- **Provider-agnostic**: LLM-провайдер — конфигурируемый параметр агента, не захардкожен.
- **Event-driven**: долгие операции (RAG-индексация, исполнение воркфлоу) — через Kafka.
- **Модульный монолит**: единый deployable artifact с логическими модулями через Spring Modulith, с возможностью декомпозиции в будущем.

---

## 2. Архитектура

### 2.1 Модульная структура (Spring Modulith)

Единый Gradle-проект с логическими модулями на уровне пакетов. Spring Modulith обеспечивает верификацию архитектурных границ, управление событиями между модулями и автоматическую документацию.

```
com.example.aiplatform/
├── chat/               # UC1: Chat API, memory, system prompts
│   ├── api/            #   публичный API модуля (контроллеры, DTO)
│   ├── internal/       #   внутренняя реализация
│   └── package-info.java
├── rag/                # UC2: RAG pipeline, ingestion, retrieval
│   ├── api/
│   └── internal/
├── workflow/           # UC3+UC5: Graph workflow engine, node types
│   ├── api/
│   └── internal/
├── tools/              # UC4: Tool registry, MCP client
│   ├── api/
│   └── internal/
├── agent/              # UC6: Agent config, model registry
│   ├── api/
│   └── internal/
├── tenant/             # Мультитенантность, security, авторизация
│   ├── api/
│   └── internal/
└── shared/             # Общие DTO, exceptions, утилиты
    └── ...
```

Межмодульное взаимодействие — через Spring Application Events (Modulith поддерживает персистентные события через Kafka или JDBC):

```java
// Пример: модуль rag публикует событие после индексации
record DocumentIndexedEvent(UUID documentId, UUID knowledgeBaseId, String tenantId, int chunkCount) {}

// Модуль agent подписывается, если нужно обновить статус
@ApplicationModuleListener
void on(DocumentIndexedEvent event) { ... }
```

Верификация границ модулей через тест:

```java
@Test
void verifyModularStructure() {
    ApplicationModules.of(AiPlatformApplication.class).verify();
}
```

### 2.2 Компонентная диаграмма

```
┌─────────────────────────────────────────────────────────────────┐
│                        API Gateway                              │
│              (Higress / Spring Cloud Gateway)                   │
│         rate limiting, auth, tenant resolution                  │
└────────────┬───────────────────────────────────┬────────────────┘
             │                                   │
    ┌────────▼────────┐                 ┌────────▼────────┐
    │  Instance #1    │                 │  Instance #N    │
    │  ┌────────────┐ │                 │  (идентичный)   │
    │  │ Chat API   │ │                 └─────────────────┘
    │  │ RAG API    │ │
    │  │ Workflow   │ │
    │  │ Tools/MCP  │ │
    │  │ Config API │ │
    │  └────────────┘ │
    │  [Caffeine cache│
    │  └────────────┘ │
    └───┬─────────┬───┘
        │         │
   ┌────▼┐   ┌───▼──┐
   │ PG  │   │Kafka │
   │+pgv │   │(KRaft│
   └─────┘   └──────┘
```

### 2.3 Стратегия горизонтального масштабирования

**Stateless-приложение** — каждый инстанс содержит одинаковый код и может обработать любой запрос. Состояние распределено:

| Что хранится | Где | Зачем |
|-------------|-----|-------|
| Chat history, system prompts, agent config, workflow definitions, tenant data | PostgreSQL | Persistent state, ACID |
| Embedding vectors | pgvector (PostgreSQL) | RAG retrieval |
| Кэш конфигов агентов, ChatModel-инстансов, промптов | Caffeine (in-process) | Быстрый доступ, TTL 1-2 мин |
| Асинхронные задачи: RAG ingestion, workflow execution events, long-running agent runs | Kafka | Развязка, масштабируемость, replay |

**Кэширование без Redis**: используем Caffeine — in-process кэш с TTL. Каждый инстанс держит свой кэш. Консистентность обеспечивается коротким TTL (1–2 минуты). При обновлении конфигурации агента публикуется Kafka-событие `AgentConfigUpdatedEvent`, все инстансы слушают этот топик и инвалидируют свой локальный кэш. Для большинства сценариев eventual consistency с задержкой до 2 минут приемлема. Если в будущем потребуется мгновенная инвалидация при высокой нагрузке — Redis можно добавить как drop-in замену для `@Cacheable`.

**Kafka consumer groups**: каждый инстанс входит в одну consumer group → задачи распределяются автоматически. При добавлении инстанса Kafka перебалансирует партиции.

**Streaming (SSE)**: ответы LLM стримятся через SSE. При использовании балансировщика необходима sticky session на уровне HTTP-connection (не на уровне cookie — SSE-соединение живёт от начала до конца ответа).

---

## 3. UC1: Chat API — Диалоговый прокси к LLM

### 3.1 Функциональные требования

- REST и SSE API для отправки сообщений и получения ответов (синхронно и стримом).
- Хранение системных промптов в БД с версионированием.
- Хранение истории диалогов (chat memory) в PostgreSQL через `JdbcChatMemoryRepository`.
- Поддержка multi-turn conversations с `conversation_id`.
- Выбор LLM-модели на уровне агента (см. UC6).

### 3.2 API Endpoints

```
POST   /api/v1/chat/completions          — синхронный ответ
POST   /api/v1/chat/completions/stream   — SSE-стрим
GET    /api/v1/conversations              — список диалогов
GET    /api/v1/conversations/{id}         — история конкретного диалога
DELETE /api/v1/conversations/{id}         — удаление диалога
```

Все запросы содержат заголовок `X-Tenant-Id` (или извлекается из JWT). В режиме single-tenant заголовок не требуется.

### 3.3 Request/Response

```json
// POST /api/v1/chat/completions
{
  "agent_id": "agent-uuid",
  "conversation_id": "conv-uuid",       // опционально, создаст новый
  "message": "Привет, расскажи о Spring AI",
  "metadata": {}                         // произвольные данные клиента
}

// Response
{
  "conversation_id": "conv-uuid",
  "message_id": "msg-uuid",
  "content": "Spring AI — это фреймворк...",
  "model": "qwen-max",
  "usage": { "prompt_tokens": 150, "completion_tokens": 200 },
  "created_at": "2026-04-10T12:00:00Z"
}
```

### 3.4 Реализация (ключевые компоненты)

```java
// ChatService — центральный сервис диалога
@Service
public class ChatService {

    private final AgentConfigService agentConfig;
    private final ChatMemory chatMemory;            // JdbcChatMemoryRepository
    private final ChatModelRegistry modelRegistry;  // резолвит ChatModel по конфигу агента

    public Flux<String> streamChat(ChatRequest request, String tenantId) {
        AgentConfig agent = agentConfig.getAgent(request.agentId(), tenantId);
        ChatModel model = modelRegistry.resolve(agent.getModelConfig());

        ChatClient client = ChatClient.builder(model)
            .defaultSystem(agent.getSystemPrompt())
            .defaultAdvisors(
                MessageChatMemoryAdvisor.builder(chatMemory).build(),
                // RAG advisor если у агента включён RAG
                agent.isRagEnabled()
                    ? new QuestionAnswerAdvisor(vectorStore) : null,
                new TenantContextAdvisor(tenantId)
            )
            .defaultTools(agent.getTools())   // UC4: tools
            .build();

        return client.prompt()
            .user(request.message())
            .advisors(a -> a.param(CHAT_MEMORY_CONVERSATION_ID_KEY, request.conversationId()))
            .stream()
            .content();
    }
}
```

### 3.5 Системные промпты

```sql
CREATE TABLE system_prompts (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       UUID NOT NULL REFERENCES tenants(id),
    agent_id        UUID NOT NULL REFERENCES agents(id),
    name            VARCHAR(255) NOT NULL,
    content         TEXT NOT NULL,
    version         INT NOT NULL DEFAULT 1,
    is_active       BOOLEAN DEFAULT TRUE,
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    updated_at      TIMESTAMPTZ DEFAULT NOW(),
    created_by      UUID,
    UNIQUE(agent_id, version)
);
```

Промпты также могут управляться через Nacos для динамических обновлений без редеплоя (через `spring-ai-alibaba-starter-config-nacos`).

### 3.6 Chat Memory

Используем стандартный Spring AI `JdbcChatMemoryRepository` с PostgreSQL. Таблица `spring_ai_chat_memory` создаётся автоматически при `spring.ai.chat.memory.repository.jdbc.initialize-schema=always`.

Дополнительная таблица метаданных для привязки к тенанту:

```sql
CREATE TABLE conversations (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       UUID NOT NULL REFERENCES tenants(id),
    agent_id        UUID NOT NULL REFERENCES agents(id),
    user_id         UUID,
    title           VARCHAR(500),
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    updated_at      TIMESTAMPTZ DEFAULT NOW(),
    metadata        JSONB DEFAULT '{}'
);

-- Row Level Security
ALTER TABLE conversations ENABLE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON conversations
    USING (tenant_id = current_setting('app.current_tenant')::UUID);
```

---

## 4. UC2: RAG — Retrieval-Augmented Generation

### 4.1 Архитектура RAG-пайплайна

```
┌──────────────┐     ┌───────────────┐     ┌──────────────┐
│  Ingestion   │────▶│    Kafka      │────▶│  Indexer     │
│  API         │     │  (rag.ingest) │     │  (consumer)  │
└──────────────┘     └───────────────┘     └──────┬───────┘
                                                   │
                                            ┌──────▼───────┐
                                            │   pgvector   │
                                            │  (embeddings)│
                                            └──────────────┘
                                                   │
┌──────────────┐     ┌───────────────┐     ┌──────▼───────┐
│  Chat API    │────▶│ RAG Advisor   │────▶│  Retriever   │
│  (query)     │     │ (Spring AI)   │     │  (similarity)│
└──────────────┘     └───────────────┘     └──────────────┘
```

### 4.2 API Endpoints

```
POST   /api/v1/knowledge-bases                    — создать базу знаний
POST   /api/v1/knowledge-bases/{id}/documents     — загрузить документ(ы)
GET    /api/v1/knowledge-bases/{id}/documents     — список документов
DELETE /api/v1/knowledge-bases/{id}/documents/{d} — удалить документ
POST   /api/v1/knowledge-bases/{id}/query         — прямой поиск (без LLM)
```

### 4.3 Ingestion Pipeline (через Kafka)

```java
// Kafka producer — при загрузке документа
@Service
public class DocumentIngestionService {

    private final KafkaTemplate<String, IngestionEvent> kafka;

    public void ingest(UUID knowledgeBaseId, MultipartFile file, String tenantId) {
        // 1. Сохраняем файл в object storage / локально
        String storagePath = fileStorage.save(file);

        // 2. Создаём запись в БД со статусом PENDING
        Document doc = documentRepo.save(new Document(knowledgeBaseId, tenantId,
            file.getOriginalFilename(), storagePath, DocumentStatus.PENDING));

        // 3. Отправляем событие в Kafka
        kafka.send("rag.ingest", new IngestionEvent(doc.getId(), tenantId, storagePath));
    }
}

// Kafka consumer — обработка индексации
@KafkaListener(topics = "rag.ingest", groupId = "rag-indexer")
public void processIngestion(IngestionEvent event) {
    // 1. Читаем документ (PDF, DOCX, TXT, MD)
    // 2. Chunking (Spring AI DocumentTransformers: TokenTextSplitter)
    // 3. Embedding (через ChatModel провайдера или отдельный embedding model)
    // 4. Сохраняем в pgvector с metadata (tenant_id, kb_id, doc_id)
    // 5. Обновляем статус: INDEXED
}
```

### 4.4 Retrieval

```java
// Кастомный VectorStore с фильтрацией по tenant_id
@Component
public class TenantAwareVectorStore implements VectorStore {

    private final PgVectorStore delegate;

    @Override
    public List<Document> similaritySearch(SearchRequest request) {
        // Добавляем фильтр по tenant_id и knowledge_base_id
        SearchRequest filtered = SearchRequest.from(request)
            .withFilterExpression(
                "tenant_id == '" + TenantContext.getCurrentTenant() + "' && " +
                "kb_id == '" + request.getMetadata().get("kb_id") + "'"
            );
        return delegate.similaritySearch(filtered);
    }
}
```

### 4.5 Схема БД

```sql
CREATE TABLE knowledge_bases (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       UUID NOT NULL REFERENCES tenants(id),
    name            VARCHAR(255) NOT NULL,
    description     TEXT,
    embedding_model VARCHAR(100) DEFAULT 'text-embedding-v3',
    chunk_size      INT DEFAULT 1000,
    chunk_overlap   INT DEFAULT 200,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE kb_documents (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    kb_id           UUID NOT NULL REFERENCES knowledge_bases(id),
    tenant_id       UUID NOT NULL,
    filename        VARCHAR(500) NOT NULL,
    storage_path    VARCHAR(1000),
    status          VARCHAR(20) DEFAULT 'PENDING',  -- PENDING, PROCESSING, INDEXED, FAILED
    chunk_count     INT DEFAULT 0,
    error_message   TEXT,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

-- pgvector таблица (создаётся Spring AI автоматически, но показана для справки)
CREATE TABLE vector_store (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    content         TEXT,
    metadata        JSONB,     -- включает tenant_id, kb_id, doc_id
    embedding       vector(1536),
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX idx_vector_store_embedding ON vector_store
    USING ivfflat (embedding vector_cosine_ops) WITH (lists = 100);
```

---

## 5. UC3 + UC5: Графовые воркфлоу

### 5.1 Концепция

Используем **Spring AI Alibaba Graph** — Java-реализацию, вдохновлённую LangGraph. Граф состоит из узлов (Node) и рёбер (Edge), управляемых глобальным состоянием (OverAllState).

**Детерминированные узлы** — узлы с фиксированной логикой (HTTP-вызов, трансформация данных, условный переход, валидация, маппинг). Результат предсказуем при одинаковых входных данных.

**Недетерминированные узлы** — узлы, использующие LLM (классификация, генерация, суммаризация, принятие решений). Результат может варьироваться.

### 5.2 Типы узлов

```
┌──────────────────────────────────────────────────┐
│              Deterministic Nodes                  │
├──────────────────────────────────────────────────┤
│ HttpCallNode     — вызов внешнего REST API       │
│ TransformNode    — трансформация данных (JQ/JSONPath) │
│ ConditionalNode  — if/else по условию            │
│ ValidatorNode    — валидация данных (JSON Schema) │
│ ScriptNode       — произвольный Groovy/JS скрипт │
│ KafkaPublishNode — отправка события в Kafka      │
│ DatabaseNode     — SQL-запрос к БД               │
│ MergeNode        — слияние результатов           │
│ DelayNode        — задержка / таймер             │
└──────────────────────────────────────────────────┘

┌──────────────────────────────────────────────────┐
│            Non-Deterministic Nodes                │
├──────────────────────────────────────────────────┤
│ LlmNode          — вызов LLM (генерация)        │
│ ClassifierNode   — классификация (QuestionClassifierNode) │
│ RagNode          — RAG-поиск + генерация         │
│ AgentNode        — вызов вложенного агента       │
│ ToolCallingNode  — вызов инструмента через LLM   │
│ HumanFeedbackNode — ожидание ввода человека      │
└──────────────────────────────────────────────────┘
```

### 5.3 Workflow Definition (JSON-формат, хранится в БД)

```json
{
  "id": "wf-uuid",
  "name": "Customer Support Pipeline",
  "tenant_id": "tenant-uuid",
  "version": 3,
  "state_keys": {
    "input": { "type": "string", "strategy": "REPLACE" },
    "category": { "type": "string", "strategy": "REPLACE" },
    "response": { "type": "string", "strategy": "REPLACE" },
    "context": { "type": "object", "strategy": "MERGE" }
  },
  "nodes": [
    {
      "id": "classifier",
      "type": "CLASSIFIER",
      "config": {
        "model_ref": "agent-model-uuid",
        "categories": ["billing", "technical", "general"],
        "prompt": "Classify the following customer query..."
      }
    },
    {
      "id": "rag_search",
      "type": "RAG",
      "config": {
        "knowledge_base_id": "kb-uuid",
        "top_k": 5
      }
    },
    {
      "id": "validate_input",
      "type": "VALIDATOR",
      "config": {
        "schema": { "type": "object", "required": ["input"] }
      }
    },
    {
      "id": "generate_response",
      "type": "LLM",
      "config": {
        "model_ref": "agent-model-uuid",
        "system_prompt_ref": "prompt-uuid",
        "temperature": 0.7
      }
    },
    {
      "id": "send_ticket",
      "type": "HTTP_CALL",
      "config": {
        "url": "https://ticketing.internal/api/tickets",
        "method": "POST",
        "body_template": "{ \"category\": \"${category}\", \"text\": \"${input}\" }"
      }
    }
  ],
  "edges": [
    { "from": "START", "to": "validate_input" },
    { "from": "validate_input", "to": "classifier" },
    {
      "from": "classifier",
      "to": {
        "billing": "send_ticket",
        "technical": "rag_search",
        "general": "generate_response"
      },
      "type": "CONDITIONAL"
    },
    { "from": "rag_search", "to": "generate_response" },
    { "from": "generate_response", "to": "END" },
    { "from": "send_ticket", "to": "END" }
  ]
}
```

### 5.4 Маппинг JSON → Spring AI Alibaba Graph (runtime)

```java
@Service
public class WorkflowEngine {

    private final Map<String, NodeFactory> nodeFactories;  // registry фабрик
    private final ChatModelRegistry modelRegistry;

    public StateGraph buildGraph(WorkflowDefinition definition, String tenantId) {
        KeyStrategyFactory keyFactory = buildKeyFactory(definition.getStateKeys());

        StateGraph graph = new StateGraph(
            definition.getName(), keyFactory,
            new WorkflowStateSerializer(OverAllState::new)
        );

        // Регистрация узлов
        for (NodeDefinition nodeDef : definition.getNodes()) {
            NodeAction action = nodeFactories.get(nodeDef.getType())
                .create(nodeDef.getConfig(), tenantId);
            graph.addNode(nodeDef.getId(), node_async(action));
        }

        // Регистрация рёбер
        for (EdgeDefinition edgeDef : definition.getEdges()) {
            if (edgeDef.isConditional()) {
                graph.addConditionalEdges(
                    edgeDef.getFrom(),
                    new WorkflowEdgeAction(edgeDef.getConditions()),
                    edgeDef.getTargetMap()
                );
            } else {
                graph.addEdge(edgeDef.getFrom(), edgeDef.getTo());
            }
        }

        return graph;
    }

    public Flux<NodeOutput> execute(UUID workflowId, Map<String, Object> input,
                                     String tenantId) {
        WorkflowDefinition def = workflowRepo.findByIdAndTenant(workflowId, tenantId);
        StateGraph graph = buildGraph(def, tenantId);
        CompiledGraph compiled = graph.compile();

        OverAllState initialState = new OverAllState();
        input.forEach(initialState::putValue);
        initialState.putValue("tenant_id", tenantId);

        return compiled.stream(initialState);
    }
}
```

### 5.5 Персистентность воркфлоу (возобновление после сбоя)

```sql
CREATE TABLE workflow_executions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workflow_id     UUID NOT NULL REFERENCES workflows(id),
    tenant_id       UUID NOT NULL,
    status          VARCHAR(20) DEFAULT 'RUNNING',  -- RUNNING, PAUSED, COMPLETED, FAILED
    current_node    VARCHAR(100),
    state_snapshot  JSONB,          -- сериализованный OverAllState
    input           JSONB,
    output          JSONB,
    error_message   TEXT,
    started_at      TIMESTAMPTZ DEFAULT NOW(),
    completed_at    TIMESTAMPTZ,
    updated_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE workflow_node_logs (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    execution_id    UUID NOT NULL REFERENCES workflow_executions(id),
    node_id         VARCHAR(100) NOT NULL,
    node_type       VARCHAR(50),
    status          VARCHAR(20),     -- STARTED, COMPLETED, FAILED, SKIPPED
    input           JSONB,
    output          JSONB,
    duration_ms     BIGINT,
    error_message   TEXT,
    executed_at     TIMESTAMPTZ DEFAULT NOW()
);
```

### 5.6 API Endpoints

```
POST   /api/v1/workflows                      — создать/обновить workflow definition
GET    /api/v1/workflows                      — список workflows
GET    /api/v1/workflows/{id}                 — получить definition
POST   /api/v1/workflows/{id}/execute         — запустить execution
GET    /api/v1/workflows/{id}/executions      — список запусков
GET    /api/v1/workflows/executions/{eid}     — статус + логи запуска
POST   /api/v1/workflows/executions/{eid}/resume  — возобновить (после human feedback)
DELETE /api/v1/workflows/{id}                 — удалить workflow
```

### 5.7 Визуальный редактор

Первым приоритетом используем **Spring AI Alibaba Admin** (`spring-ai-alibaba-admin`), который предоставляет визуальный редактор воркфлоу, трассировку и управление промптами. Admin подключается к бэкенду через REST API и Nacos.

Если возможностей Admin недостаточно (например, нужен кастомный drag-and-drop, интеграция с корпоративным UI), разрабатываем **React-приложение** с использованием библиотеки React Flow для визуального построения графов. Конфигурация графа сохраняется как JSON через API.

---

## 6. UC4: Tools и MCP-серверы

### 6.1 Архитектура

```
┌─────────────────────────────────────────────────────────────┐
│                       Agent Config                           │
│                                                             │
│  tools: [                                                   │
│    { type: "FUNCTION", ref: "weather-api" },                │
│    { type: "MCP", server_name: "github" }  ← из app.mcp    │
│  ]                                                          │
└──────────┬──────────────────────────┬───────────────────────┘
           │                          │
    ┌──────▼──────┐           ┌──────▼──────────┐
    │ Function    │           │  MCP Client     │
    │ Tool        │           │  Manager        │
    │ Callbacks   │           │  (from YAML)    │
    └─────────────┘           └──────┬──────────┘
                                     │
                              ┌──────▼──────────┐
                              │  External MCP   │
                              │  Servers        │
                              │  (configured    │
                              │   in YAML)      │
                              └─────────────────┘
```

### 6.2 MCP-серверы через application.yaml (глобальные для всех тенантов)

MCP-серверы настраиваются централизованно в конфигурации приложения. Они доступны всем тенантам. Агент ссылается на сервер по `name`.

```yaml
app:
  mcp:
    servers:
      - name: github
        url: https://mcp.github.com/sse
        transport: sse
        enabled: true
      - name: internal-crm
        url: https://crm.internal/mcp
        transport: streamable-http
        enabled: true
      - name: jira
        url: https://mcp.atlassian.com/sse
        transport: sse
        enabled: false           # выключен, но сконфигурирован
```

Nacos MCP Registry доступен как опция, но **выключен по умолчанию**:

```yaml
spring:
  ai:
    alibaba:
      mcp:
        nacos:
          enabled: false         # включить при необходимости
```

### 6.3 Реализация MCP Client Manager

```java
@Component
public class McpClientManager {

    private final ConcurrentMap<String, McpSyncClient> clients = new ConcurrentHashMap<>();
    private final McpServersProperties mcpProperties;  // @ConfigurationProperties("app.mcp")

    @PostConstruct
    void initClients() {
        mcpProperties.getServers().stream()
            .filter(McpServerConfig::isEnabled)
            .forEach(server -> {
                McpClientTransport transport = switch (server.getTransport()) {
                    case "sse" -> new SseClientTransport(server.getUrl());
                    case "streamable-http" -> new StreamableHttpClientTransport(server.getUrl());
                    default -> throw new IllegalArgumentException(
                        "Unknown transport: " + server.getTransport());
                };
                McpSyncClient client = McpSyncClient.builder(transport).build();
                client.initialize();
                clients.put(server.getName(), client);
            });
    }

    /**
     * Получить tool callbacks по имени MCP-сервера.
     * Имя берётся из конфигурации агента.
     */
    public List<ToolCallback> getToolCallbacks(String serverName) {
        McpSyncClient client = clients.get(serverName);
        if (client == null) {
            throw new McpServerNotFoundException("MCP server not found: " + serverName);
        }
        return McpToolUtils.toToolCallbacks(client.listTools());
    }

    /** Список всех доступных серверов (для UI/API). */
    public List<String> getAvailableServers() {
        return List.copyOf(clients.keySet());
    }
}
```

### 6.4 Регистрация инструментов (tools в БД)

```sql
CREATE TABLE tool_definitions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       UUID NOT NULL REFERENCES tenants(id),
    name            VARCHAR(100) NOT NULL,
    description     TEXT,
    type            VARCHAR(20) NOT NULL,  -- FUNCTION, HTTP_API, MCP
    config          JSONB NOT NULL,
    -- Для FUNCTION: { "bean_name": "weatherService", "method": "getWeather" }
    -- Для HTTP_API: { "url": "...", "method": "GET", "headers": {...}, "auth": {...} }
    -- Для MCP: { "server_name": "github" }  ← ссылка на app.mcp.servers[].name
    is_active       BOOLEAN DEFAULT TRUE,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE agent_tools (
    agent_id        UUID NOT NULL REFERENCES agents(id),
    tool_id         UUID NOT NULL REFERENCES tool_definitions(id),
    PRIMARY KEY (agent_id, tool_id)
);
```

### 6.5 Tool Registry

```java
@Service
public class DynamicToolRegistry {

    private final ToolDefinitionRepository toolRepo;
    private final ApplicationContext appContext;
    private final McpClientManager mcpManager;

    /**
     * Резолвит список ToolCallback по агенту.
     * Результат кэшируется в Caffeine (TTL 2 мин).
     */
    @Cacheable(value = "agentTools", key = "#agentId")
    public List<ToolCallback> resolveTools(UUID agentId, String tenantId) {
        List<ToolDefinition> defs = toolRepo.findByAgentAndTenant(agentId, tenantId);
        return defs.stream()
            .map(this::toToolCallback)
            .toList();
    }

    private ToolCallback toToolCallback(ToolDefinition def) {
        return switch (def.getType()) {
            case FUNCTION -> {
                Object bean = appContext.getBean(def.getConfig().getString("bean_name"));
                yield FunctionToolCallback.builder(def.getName(), bean)
                    .description(def.getDescription())
                    .build();
            }
            case HTTP_API -> new HttpApiToolCallback(def);
            case MCP -> mcpManager.getToolCallbacks(def.getConfig().getString("server_name"));
        };
    }
}
```

### 6.6 API Endpoints

```
POST   /api/v1/tools                — зарегистрировать инструмент
GET    /api/v1/tools                — список инструментов тенанта
PUT    /api/v1/tools/{id}           — обновить
DELETE /api/v1/tools/{id}           — удалить
POST   /api/v1/tools/{id}/test      — тестовый вызов
POST   /api/v1/agents/{id}/tools    — привязать инструмент к агенту
DELETE /api/v1/agents/{id}/tools/{tid} — отвязать
GET    /api/v1/mcp/servers           — список доступных MCP-серверов (из YAML)
GET    /api/v1/mcp/servers/{name}/tools — список инструментов конкретного MCP-сервера
```

---

## 7. UC6: Конфигурация LLM-моделей и агентов

### 7.1 Model Registry

```sql
CREATE TABLE model_providers (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       UUID NOT NULL REFERENCES tenants(id),
    name            VARCHAR(100) NOT NULL,      -- "OpenAI Production", "Ollama Local"
    type            VARCHAR(50) NOT NULL,       -- OPENAI, ANTHROPIC, DASHSCOPE, OLLAMA
    base_url        VARCHAR(500),               -- для кастомных endpoints
    api_key_encrypted VARCHAR(500),             -- шифруем AES-256
    default_model   VARCHAR(100),
    is_active       BOOLEAN DEFAULT TRUE,
    config          JSONB DEFAULT '{}',         -- доп. параметры (timeout, max_retries)
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE agents (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       UUID NOT NULL REFERENCES tenants(id),
    name            VARCHAR(255) NOT NULL,
    description     TEXT,
    type            VARCHAR(30) DEFAULT 'CHATBOT',  -- CHATBOT, WORKFLOW, REACT_AGENT
    model_provider_id UUID REFERENCES model_providers(id),
    model_name      VARCHAR(100),                   -- конкретная модель, e.g. "gpt-4o"
    model_options   JSONB DEFAULT '{}',             -- temperature, max_tokens, top_p...
    system_prompt_id UUID REFERENCES system_prompts(id),
    rag_enabled     BOOLEAN DEFAULT FALSE,
    knowledge_base_id UUID REFERENCES knowledge_bases(id),
    workflow_id     UUID REFERENCES workflows(id),  -- для type=WORKFLOW
    is_active       BOOLEAN DEFAULT TRUE,
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    updated_at      TIMESTAMPTZ DEFAULT NOW()
);
```

### 7.2 ChatModel Registry (runtime)

```java
@Service
public class ChatModelRegistry {

    private final ModelProviderRepository providerRepo;
    private final EncryptionService encryption;

    /**
     * Создаёт ChatModel по конфигурации провайдера и агента.
     * Результат кэшируется в Caffeine (TTL 2 мин).
     * При обновлении провайдера кэш инвалидируется через ApplicationEvent.
     */
    @Cacheable(value = "chatModels", key = "#config.modelProviderId + ':' + #config.modelName")
    public ChatModel resolve(AgentModelConfig config) {
        ModelProvider provider = providerRepo.findById(config.getModelProviderId())
            .orElseThrow();
        String apiKey = encryption.decrypt(provider.getApiKeyEncrypted());

        return switch (provider.getType()) {
            case OPENAI -> OpenAiChatModel.builder()
                .apiKey(apiKey)
                .baseUrl(provider.getBaseUrl())
                .defaultOptions(OpenAiChatOptions.builder()
                    .model(config.getModelName())
                    .temperature(config.getTemperature())
                    .maxTokens(config.getMaxTokens())
                    .build())
                .build();

            case ANTHROPIC -> AnthropicChatModel.builder()
                .apiKey(apiKey)
                .defaultOptions(AnthropicChatOptions.builder()
                    .model(config.getModelName())
                    .temperature(config.getTemperature())
                    .build())
                .build();

            case DASHSCOPE -> DashScopeChatModel.builder()
                .apiKey(apiKey)
                .defaultOptions(DashScopeChatOptions.builder()
                    .model(config.getModelName())
                    .build())
                .build();

            case OLLAMA -> OllamaChatModel.builder()
                .baseUrl(provider.getBaseUrl())
                .defaultOptions(OllamaChatOptions.builder()
                    .model(config.getModelName())
                    .build())
                .build();
        };
    }
}
```

### 7.3 Конфигурация кэширования (Caffeine)

```java
@Configuration
@EnableCaching
public class CacheConfig {

    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager manager = new CaffeineCacheManager();
        manager.setCaffeine(Caffeine.newBuilder()
            .maximumSize(500)
            .expireAfterWrite(Duration.ofMinutes(2))
            .recordStats());
        return manager;
    }
}

// Инвалидация кэша при обновлении конфигурации
@Component
public class CacheInvalidationListener {

    private final CacheManager cacheManager;

    /** Локальная инвалидация через Spring Events */
    @EventListener
    void onAgentUpdated(AgentConfigUpdatedEvent event) {
        Cache cache = cacheManager.getCache("chatModels");
        if (cache != null) cache.evict(event.cacheKey());
    }

    /** Кросс-инстансная инвалидация через Kafka */
    @KafkaListener(topics = "cache.invalidation", groupId = "${random.uuid}")
    void onCacheInvalidation(CacheInvalidationEvent event) {
        Cache cache = cacheManager.getCache(event.cacheName());
        if (cache != null) cache.evict(event.key());
    }
}
```

### 7.4 API Endpoints

```
# Model Providers
POST   /api/v1/model-providers       — добавить провайдера
GET    /api/v1/model-providers       — список
PUT    /api/v1/model-providers/{id}  — обновить (ключ, URL)
DELETE /api/v1/model-providers/{id}  — удалить
POST   /api/v1/model-providers/{id}/test  — проверить подключение

# Agents
POST   /api/v1/agents                — создать агента
GET    /api/v1/agents                — список агентов
GET    /api/v1/agents/{id}           — детали агента
PUT    /api/v1/agents/{id}           — обновить конфигурацию
DELETE /api/v1/agents/{id}           — удалить
POST   /api/v1/agents/{id}/clone     — клонировать агента
```

---

## 8. Мультитенантность

### 8.1 Режимы работы

Платформа поддерживает два режима, управляемых конфигурацией:

| Режим | `app.tenant.mode` | Описание |
|-------|-------------------|----------|
| **single** | `single` | Один дефолтный тенант, без JWT-авторизации. Для разработки и отладки. |
| **multi** | `multi` | Полная мультитенантность с RLS, JWT, изоляцией данных. Для продакшена. |

### 8.2 Single-tenant режим (development)

При `app.tenant.mode=single`:
- При старте приложения автоматически создаётся дефолтный тенант (если не существует).
- `TenantFilter` не требует заголовок `X-Tenant-Id` и JWT — всегда использует `default-id`.
- Spring Security переключается на `permitAll()` (или используется статический dev-токен).
- RLS-политики продолжают работать — код остаётся tenant-aware, просто всегда с одним tenant_id.
- Переход к multi-tenant не требует изменений в бизнес-логике.

```java
@Component
@ConditionalOnProperty(name = "app.tenant.mode", havingValue = "single")
public class SingleTenantInitializer implements ApplicationRunner {

    private final TenantRepository tenantRepo;
    private final TenantProperties props;

    @Override
    public void run(ApplicationArguments args) {
        if (tenantRepo.findById(props.getDefaultId()).isEmpty()) {
            tenantRepo.save(new Tenant(
                props.getDefaultId(),
                props.getDefaultName(),
                "default",
                "ENTERPRISE"
            ));
        }
    }
}

@Component
@ConditionalOnProperty(name = "app.tenant.mode", havingValue = "single")
public class SingleTenantFilter extends OncePerRequestFilter {

    private final TenantProperties props;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                     HttpServletResponse response,
                                     FilterChain chain) throws ServletException, IOException {
        TenantContext.setCurrentTenant(props.getDefaultId().toString());
        try {
            chain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }
}
```

### 8.3 Multi-tenant режим (production)

Используем **Row-Level Security (RLS)** в PostgreSQL — единая БД, единая схема, изоляция через политики.

```sql
-- Таблица тенантов
CREATE TABLE tenants (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name            VARCHAR(255) NOT NULL,
    slug            VARCHAR(100) UNIQUE NOT NULL,
    plan            VARCHAR(30) DEFAULT 'FREE',    -- FREE, PRO, ENTERPRISE
    settings        JSONB DEFAULT '{}',
    is_active       BOOLEAN DEFAULT TRUE,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE tenant_users (
    tenant_id       UUID NOT NULL REFERENCES tenants(id),
    user_id         UUID NOT NULL,
    role            VARCHAR(30) DEFAULT 'MEMBER',  -- OWNER, ADMIN, MEMBER
    PRIMARY KEY (tenant_id, user_id)
);
```

### 8.4 Tenant Context (per-request, multi-tenant)

```java
@Component
@ConditionalOnProperty(name = "app.tenant.mode", havingValue = "multi")
public class MultiTenantFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                     HttpServletResponse response,
                                     FilterChain chain) throws ServletException, IOException {
        String tenantId = extractTenantId(request);  // из JWT
        TenantContext.setCurrentTenant(tenantId);
        try {
            chain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }
}

// ThreadLocal контекст (используется обоими режимами)
public class TenantContext {
    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();
    public static void setCurrentTenant(String tenantId) { CURRENT.set(tenantId); }
    public static String getCurrentTenant() { return CURRENT.get(); }
    public static void clear() { CURRENT.remove(); }
}
```

### 8.5 Hibernate-фильтр (дополнительная защита на уровне ORM)

```java
@Entity
@FilterDef(name = "tenantFilter", parameters = @ParamDef(name = "tenantId", type = UUID.class))
@Filter(name = "tenantFilter", condition = "tenant_id = :tenantId")
public class Agent {
    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;
    // ...
}
```

---

## 9. Инфраструктура и DevOps

### 9.1 Docker Compose (development)

```yaml
services:
  postgres:
    image: pgvector/pgvector:pg16
    environment:
      POSTGRES_DB: ai_platform
      POSTGRES_USER: app
      POSTGRES_PASSWORD: secret
    ports: ["5432:5432"]
    volumes:
      - pgdata:/var/lib/postgresql/data
      - ./sql/init.sql:/docker-entrypoint-initdb.d/init.sql

  kafka:
    image: confluentinc/cp-kafka:7.7.0
    environment:
      KAFKA_NODE_ID: 1
      KAFKA_PROCESS_ROLES: broker,controller
      KAFKA_CONTROLLER_QUORUM_VOTERS: 1@kafka:9093
      KAFKA_LISTENERS: PLAINTEXT://0.0.0.0:9092,CONTROLLER://0.0.0.0:9093
      KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://kafka:9092
      KAFKA_LISTENER_SECURITY_PROTOCOL_MAP: PLAINTEXT:PLAINTEXT,CONTROLLER:PLAINTEXT
      KAFKA_CONTROLLER_LISTENER_NAMES: CONTROLLER
      KAFKA_INTER_BROKER_LISTENER_NAME: PLAINTEXT
      KAFKA_AUTO_CREATE_TOPICS_ENABLE: "true"
      KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1
      CLUSTER_ID: "MkU3OEVBNTcwNTJENDM2Qk"
    ports: ["9092:9092"]

  app:
    build: .
    depends_on: [postgres, kafka]
    environment:
      SPRING_PROFILES_ACTIVE: dev
      SPRING_DATASOURCE_URL: jdbc:postgresql://postgres:5432/ai_platform
      SPRING_KAFKA_BOOTSTRAP_SERVERS: kafka:9092
      APP_TENANT_MODE: single
    ports: ["8080:8080"]

volumes:
  pgdata:
```

> **Примечание**: Kafka работает в режиме KRaft (без ZooKeeper). Nacos не включён в dev compose — подключается опционально при необходимости.

### 9.2 Kubernetes (production)

```yaml
# Deployment — горизонтально масштабируемый
apiVersion: apps/v1
kind: Deployment
metadata:
  name: ai-platform
spec:
  replicas: 3
  selector:
    matchLabels:
      app: ai-platform
  template:
    spec:
      containers:
      - name: app
        image: ai-platform:latest
        resources:
          requests: { cpu: "500m", memory: "1Gi" }
          limits:   { cpu: "2",    memory: "4Gi" }
        env:
        - name: SPRING_PROFILES_ACTIVE
          value: "prod"
        - name: APP_TENANT_MODE
          value: "multi"
        readinessProbe:
          httpGet: { path: /actuator/health/readiness, port: 8080 }
        livenessProbe:
          httpGet: { path: /actuator/health/liveness, port: 8080 }
---
# HPA — автоскейлинг
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: ai-platform-hpa
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: ai-platform
  minReplicas: 2
  maxReplicas: 20
  metrics:
  - type: Resource
    resource:
      name: cpu
      target: { type: Utilization, averageUtilization: 70 }
```

### 9.3 Observability

- **Tracing**: Spring AI Alibaba + ARMS Observation → OpenTelemetry → Jaeger/Grafana Tempo.
- **Metrics**: Micrometer → Prometheus → Grafana. Ключевые метрики: `llm.request.duration`, `llm.tokens.total`, `workflow.execution.duration`, `rag.retrieval.latency`.
- **Logging**: SLF4J + Logback → ELK / Loki. Structured JSON logs с `tenant_id`, `conversation_id`, `trace_id`.

---

## 10. Безопасность

### 10.1 Аутентификация и авторизация

- **Multi-tenant mode**: JWT-токены с claim `tenant_id` и `roles`, Spring Security с кастомным `TenantAwareAuthFilter`.
- **Single-tenant mode**: авторизация отключена (`permitAll()`), для быстрой отладки.
- API-ключи для machine-to-machine интеграций (оба режима).
- RBAC: Owner → Admin → Member (на уровне тенанта).

### 10.2 Шифрование

- API-ключи LLM-провайдеров шифруются AES-256 перед сохранением в БД.
- TLS для всех межсервисных коммуникаций.
- Secrets хранятся в Kubernetes Secrets или Vault.

### 10.3 Rate Limiting

- На уровне API Gateway: per-tenant, per-user.
- Квоты на токены LLM: ежедневные/ежемесячные лимиты по тарифному плану.

---

## 11. Порядок реализации (фазы)

### Фаза 1: Foundation (2-3 недели)
- [ ] Gradle-проект с Spring Modulith scaffold
- [ ] Верификация модульной структуры (`ApplicationModules.verify()`)
- [ ] PostgreSQL + Flyway миграции (tenants, users, agents, model_providers)
- [ ] Мультитенантность (TenantFilter с single/multi режимами)
- [ ] SingleTenantInitializer для dev-режима
- [ ] ChatModelRegistry с поддержкой OpenAI и DashScope
- [ ] Базовый Chat API (POST /chat/completions + SSE stream)
- [ ] JdbcChatMemoryRepository интеграция
- [ ] Caffeine cache setup
- [ ] Docker Compose для dev-среды (PostgreSQL + Kafka KRaft)
- [ ] Spring Security (с `permitAll()` для single-tenant)

### Фаза 2: RAG + Tools (2-3 недели)
- [ ] pgvector setup + TenantAwareVectorStore
- [ ] Knowledge Base CRUD API
- [ ] Kafka-based ingestion pipeline
- [ ] Document processing (PDF, DOCX, MD, TXT)
- [ ] QuestionAnswerAdvisor интеграция
- [ ] Tool registry (FUNCTION + HTTP_API)
- [ ] MCP Client Manager (из application.yaml)
- [ ] API для просмотра MCP-серверов и их инструментов

### Фаза 3: Workflows (3-4 недели)
- [ ] Spring AI Alibaba Graph интеграция
- [ ] Node factories для всех типов узлов
- [ ] Workflow Definition CRUD API
- [ ] JSON → StateGraph маппинг (WorkflowEngine)
- [ ] Workflow execution с персистентностью состояния
- [ ] Human-in-the-loop (pause/resume)
- [ ] Комбинирование детерминированных и LLM-узлов

### Фаза 4: Studio + Polish (2-3 недели)
- [ ] Spring AI Alibaba Admin интеграция
- [ ] Система промптов (CRUD + версионирование)
- [ ] Observability (OpenTelemetry, метрики)
- [ ] Rate limiting и квоты
- [ ] API documentation (OpenAPI/Swagger)
- [ ] Integration tests + Modulith Architecture Tests
- [ ] Kubernetes manifests + Helm chart

### Фаза 5: Production Hardening (1-2 недели)
- [ ] Load testing (k6/Gatling)
- [ ] Circuit breakers для LLM-вызовов (Resilience4j)
- [ ] Graceful shutdown (drain Kafka consumers, SSE connections)
- [ ] Backup/restore стратегия для PostgreSQL
- [ ] Мониторинг: dashboards, алерты
- [ ] Security audit
- [ ] Кросс-инстансная инвалидация кэша через Kafka

---

## 12. Ключевые зависимости (build.gradle.kts)

```kotlin
plugins {
    java
    id("org.springframework.boot") version "3.5.3"
    id("io.spring.dependency-management") version "1.1.7"
}

val springAiVersion = "1.1.2"
val springAiAlibabaVersion = "1.1.2.0"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(17)
    }
}

dependencies {
    // === Spring Modulith ===
    implementation("org.springframework.modulith:spring-modulith-starter-core")
    implementation("org.springframework.modulith:spring-modulith-events-kafka")
    testImplementation("org.springframework.modulith:spring-modulith-starter-test")

    // === Spring AI Alibaba Agent Framework (Graph + ReactAgent) ===
    implementation("com.alibaba.cloud.ai:spring-ai-alibaba-agent-framework:$springAiAlibabaVersion")

    // === LLM Providers ===
    implementation("com.alibaba.cloud.ai:spring-ai-alibaba-starter-dashscope:$springAiAlibabaVersion")
    implementation("org.springframework.ai:spring-ai-starter-model-openai")
    implementation("org.springframework.ai:spring-ai-starter-model-anthropic")
    implementation("org.springframework.ai:spring-ai-starter-model-ollama")

    // === Chat Memory (JDBC) ===
    implementation("org.springframework.ai:spring-ai-starter-model-chat-memory-repository-jdbc")

    // === RAG: pgvector + Advisor ===
    implementation("org.springframework.ai:spring-ai-starter-vector-store-pgvector")
    implementation("org.springframework.ai:spring-ai-advisors-vector-store")

    // === Nacos (опционально, для dynamic config и MCP registry) ===
    implementation("com.alibaba.cloud.ai:spring-ai-alibaba-starter-config-nacos:$springAiAlibabaVersion")

    // === Observability ===
    implementation("com.alibaba.cloud.ai:spring-ai-alibaba-starter-graph-observation:$springAiAlibabaVersion")
    implementation("io.micrometer:micrometer-registry-otlp")

    // === Spring Boot starters ===
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.kafka:spring-kafka")

    // === Caching (Caffeine, in-process) ===
    implementation("org.springframework.boot:spring-boot-starter-cache")
    implementation("com.github.ben-manes.caffeine:caffeine")

    // === Database ===
    runtimeOnly("org.postgresql:postgresql")
    implementation("org.flywaydb:flyway-core")
    implementation("org.flywaydb:flyway-database-postgresql")

    // === Resilience ===
    implementation("io.github.resilience4j:resilience4j-spring-boot3")

    // === Lombok ===
    compileOnly("org.projectlombok:lombok")
    annotationProcessor("org.projectlombok:lombok")

    // === Testing ===
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:postgresql")
    testImplementation("org.testcontainers:kafka")
}

dependencyManagement {
    imports {
        mavenBom("org.springframework.ai:spring-ai-bom:$springAiVersion")
        mavenBom("org.springframework.modulith:spring-modulith-bom:1.3.1")
    }
}
```

---

## 13. Конфигурация (application.yml)

```yaml
spring:
  application:
    name: ai-platform

  datasource:
    url: jdbc:postgresql://${DB_HOST:localhost}:5432/${DB_NAME:ai_platform}
    username: ${DB_USER:app}
    password: ${DB_PASS:secret}
    hikari:
      maximum-pool-size: 20

  jpa:
    hibernate:
      ddl-auto: validate   # Flyway управляет схемой
    properties:
      hibernate.dialect: org.hibernate.dialect.PostgreSQLDialect

  flyway:
    enabled: true
    locations: classpath:db/migration

  ai:
    chat:
      memory:
        repository:
          jdbc:
            initialize-schema: always
            platform: postgres
    vectorstore:
      pgvector:
        dimensions: 1536
        index-type: HNSW
        distance-type: COSINE_DISTANCE
    alibaba:
      mcp:
        nacos:
          enabled: false        # выключено по умолчанию

  kafka:
    bootstrap-servers: ${KAFKA_SERVERS:localhost:9092}
    consumer:
      group-id: ai-platform
      auto-offset-reset: earliest
      key-deserializer: org.apache.kafka.common.serialization.StringDeserializer
      value-deserializer: org.springframework.kafka.support.serializer.JsonDeserializer
    producer:
      key-serializer: org.apache.kafka.common.serialization.StringSerializer
      value-serializer: org.springframework.kafka.support.serializer.JsonSerializer

  cache:
    type: caffeine
    caffeine:
      spec: maximumSize=500,expireAfterWrite=120s

# Observability
management:
  endpoints:
    web:
      exposure:
        include: health,info,prometheus,metrics
  tracing:
    sampling:
      probability: 1.0

# Custom
app:
  tenant:
    mode: ${TENANT_MODE:single}   # single | multi
    default-id: "00000000-0000-0000-0000-000000000000"
    default-name: "Development"

  security:
    enabled: ${SECURITY_ENABLED:false}   # true в multi-tenant
    jwt:
      secret: ${JWT_SECRET:dev-secret-change-in-production}
      expiration: 86400
    encryption:
      key: ${ENCRYPTION_KEY:dev-key-change-in-production}

  rate-limiting:
    default-rpm: 60
    default-daily-tokens: 100000

  mcp:
    servers: []
    # Пример:
    # - name: github
    #   url: https://mcp.github.com/sse
    #   transport: sse
    #   enabled: true
```

### 13.1 Профиль dev (application-dev.yml)

```yaml
app:
  tenant:
    mode: single
  security:
    enabled: false

spring:
  jpa:
    show-sql: true

logging:
  level:
    org.springframework.ai: DEBUG
    com.example.aiplatform: DEBUG
```

### 13.2 Профиль prod (application-prod.yml)

```yaml
app:
  tenant:
    mode: multi
  security:
    enabled: true

spring:
  jpa:
    show-sql: false

  cache:
    caffeine:
      spec: maximumSize=1000,expireAfterWrite=120s

logging:
  level:
    root: WARN
    com.example.aiplatform: INFO
```
