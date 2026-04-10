package com.example.aiplatform.tenant.internal;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@ConfigurationProperties(prefix = "app.tenant")
public class TenantProperties {

    /** Режим работы: {@code single} или {@code multi}. */
    private String mode = "single";

    /** UUID дефолтного тенанта для single-tenant режима. */
    private UUID defaultId = UUID.fromString("00000000-0000-0000-0000-000000000001");

    /** Отображаемое имя дефолтного тенанта. */
    private String defaultName = "Default Tenant";

    public String getMode() { return mode; }
    public void setMode(String mode) { this.mode = mode; }

    public UUID getDefaultId() { return defaultId; }
    public void setDefaultId(UUID defaultId) { this.defaultId = defaultId; }

    public String getDefaultName() { return defaultName; }
    public void setDefaultName(String defaultName) { this.defaultName = defaultName; }
}
