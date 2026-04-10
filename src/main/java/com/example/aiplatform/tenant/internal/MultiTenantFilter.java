package com.example.aiplatform.tenant.internal;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * В multi-tenant режиме извлекает tenant_id из JWT-токена или заголовка X-Tenant-Id.
 * Порядок приоритета: JWT claim {@code tenant_id} → заголовок X-Tenant-Id.
 */
@Component
@ConditionalOnProperty(name = "app.tenant.mode", havingValue = "multi")
class MultiTenantFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(MultiTenantFilter.class);
    private static final String HEADER_TENANT = "X-Tenant-Id";
    private static final String CLAIM_TENANT = "tenant_id";
    private static final String BEARER_PREFIX = "Bearer ";

    @Value("${app.security.jwt-secret:change-me-in-production-256bit-secret}")
    private String jwtSecret;

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain chain) throws ServletException, IOException {
        try {
            String tenantId = resolveTenantId(request);
            if (tenantId == null || tenantId.isBlank()) {
                response.sendError(HttpStatus.UNAUTHORIZED.value(), "Missing tenant context");
                return;
            }
            TenantContext.setCurrentTenant(tenantId);
            chain.doFilter(request, response);
        } catch (JwtException e) {
            log.warn("Invalid JWT token: {}", e.getMessage());
            response.sendError(HttpStatus.UNAUTHORIZED.value(), "Invalid token");
        } finally {
            TenantContext.clear();
        }
    }

    private String resolveTenantId(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (authorization != null && authorization.startsWith(BEARER_PREFIX)) {
            String token = authorization.substring(BEARER_PREFIX.length());
            Claims claims = Jwts.parser()
                    .verifyWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return claims.get(CLAIM_TENANT, String.class);
        }
        return request.getHeader(HEADER_TENANT);
    }
}
