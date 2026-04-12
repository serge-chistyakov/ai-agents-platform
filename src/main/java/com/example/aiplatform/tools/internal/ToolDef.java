package com.example.aiplatform.tools.internal;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * Определение инструмента, доступного агенту.
 * Таблица: tool_definitions.
 */
@Entity
@Table(name = "tool_definitions")
public class ToolDef {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ToolType type;

    /**
     * Конфигурация инструмента (зависит от типа):
     * HTTP_API: { "url": "...", "method": "POST", "headers": {}, "inputSchema": {...} }
     * MCP:      { "server": "serverName", "toolName": "..." }
     * FUNCTION: { "beanName": "..." }
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> definition = Map.of();

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt = OffsetDateTime.now();

    protected ToolDef() {}

    public ToolDef(UUID tenantId, String name, String description, ToolType type,
                   Map<String, Object> definition) {
        this.tenantId = tenantId;
        this.name = name;
        this.description = description;
        this.type = type;
        this.definition = definition;
    }

    @PreUpdate
    void onUpdate() { this.updatedAt = OffsetDateTime.now(); }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public ToolType getType() { return type; }
    public void setType(ToolType type) { this.type = type; }
    public Map<String, Object> getDefinition() { return definition; }
    public void setDefinition(Map<String, Object> definition) { this.definition = definition; }
    public boolean isActive() { return isActive; }
    public void setActive(boolean active) { isActive = active; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
}
