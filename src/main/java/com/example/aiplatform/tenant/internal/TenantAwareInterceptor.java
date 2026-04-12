package com.example.aiplatform.tenant.internal;

import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;

/**
 * После того как TenantFilter проставил TenantContext,
 * этот интерцептор устанавливает PostgreSQL session variable
 * app.current_tenant — на неё ссылаются RLS-политики.
 */
@Component
class TenantAwareInterceptor implements HandlerInterceptor {

    private final DataSource dataSource;

    TenantAwareInterceptor(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public boolean preHandle(HttpServletRequest request,
                             HttpServletResponse response,
                             Object handler) throws Exception {
        String tenantId = TenantContext.getCurrentTenant();
        if (tenantId != null) {
            Connection conn = DataSourceUtils.getConnection(dataSource);
            try {
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT set_config('app.current_tenant', ?, false)")) {
                    ps.setString(1, tenantId);
                    ps.execute();
                }
            } finally {
                DataSourceUtils.releaseConnection(conn, dataSource);
            }
        }
        return true;
    }
}
