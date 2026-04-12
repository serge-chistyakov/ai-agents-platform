package com.example.aiplatform.tenant.api;

import com.example.aiplatform.tenant.internal.TenantContext;

/**
 * Публичный API модуля tenant — доступ к текущему tenant_id для других модулей.
 * Методы set/clear используются в Kafka consumers, которые выполняются вне HTTP-запроса.
 */
public final class TenantContextApi {

    private TenantContextApi() {}

    public static String getCurrentTenant() {
        return TenantContext.getCurrentTenant();
    }

    public static void setCurrentTenant(String tenantId) {
        TenantContext.setCurrentTenant(tenantId);
    }

    public static void clear() {
        TenantContext.clear();
    }
}
