package com.example.aiplatform.tenant.api;

import com.example.aiplatform.tenant.internal.TenantContext;

/**
 * Публичный API модуля tenant — доступ к текущему tenant_id для других модулей.
 */
public final class TenantContextApi {

    private TenantContextApi() {}

    public static String getCurrentTenant() {
        return TenantContext.getCurrentTenant();
    }
}
