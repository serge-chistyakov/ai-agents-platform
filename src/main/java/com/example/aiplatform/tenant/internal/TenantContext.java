package com.example.aiplatform.tenant.internal;

/**
 * Хранит текущий tenant_id в ThreadLocal на время обработки HTTP-запроса.
 * Используется обоими режимами (single и multi).
 */
public final class TenantContext {

    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();

    private TenantContext() {}

    public static void setCurrentTenant(String tenantId) {
        CURRENT.set(tenantId);
    }

    public static String getCurrentTenant() {
        return CURRENT.get();
    }

    public static void clear() {
        CURRENT.remove();
    }
}
