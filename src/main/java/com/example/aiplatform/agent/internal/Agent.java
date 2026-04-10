package com.example.aiplatform.agent.internal;

import jakarta.persistence.*;
import org.hibernate.annotations.Filter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "agents")
@Filter(name = "tenantFilter", condition = "tenant_id = :tenantId")
public class Agent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(nullable = false)
    private String name;

    @Column
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AgentType type = AgentType.CHATBOT;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "model_provider_id")
    private ModelProvider modelProvider;

    @Column(name = "model_name")
    private String modelName;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "model_options", columnDefinition = "jsonb")
    private Map<String, Object> modelOptions = Map.of();

    @Column(name = "system_prompt_id")
    private UUID systemPromptId;

    @Column(name = "rag_enabled", nullable = false)
    private boolean ragEnabled = false;

    @Column(name = "knowledge_base_id")
    private UUID knowledgeBaseId;

    @Column(name = "workflow_id")
    private UUID workflowId;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt = OffsetDateTime.now();

    protected Agent() {}

    public Agent(UUID tenantId, String name) {
        this.tenantId = tenantId;
        this.name = name;
    }

    @PreUpdate
    void onUpdate() { this.updatedAt = OffsetDateTime.now(); }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public AgentType getType() { return type; }
    public void setType(AgentType type) { this.type = type; }
    public ModelProvider getModelProvider() { return modelProvider; }
    public void setModelProvider(ModelProvider modelProvider) { this.modelProvider = modelProvider; }
    public String getModelName() { return modelName; }
    public void setModelName(String modelName) { this.modelName = modelName; }
    public Map<String, Object> getModelOptions() { return modelOptions; }
    public void setModelOptions(Map<String, Object> modelOptions) { this.modelOptions = modelOptions; }
    public UUID getSystemPromptId() { return systemPromptId; }
    public void setSystemPromptId(UUID systemPromptId) { this.systemPromptId = systemPromptId; }
    public boolean isRagEnabled() { return ragEnabled; }
    public void setRagEnabled(boolean ragEnabled) { this.ragEnabled = ragEnabled; }
    public UUID getKnowledgeBaseId() { return knowledgeBaseId; }
    public void setKnowledgeBaseId(UUID knowledgeBaseId) { this.knowledgeBaseId = knowledgeBaseId; }
    public UUID getWorkflowId() { return workflowId; }
    public void setWorkflowId(UUID workflowId) { this.workflowId = workflowId; }
    public boolean isActive() { return isActive; }
    public void setActive(boolean active) { isActive = active; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
}
