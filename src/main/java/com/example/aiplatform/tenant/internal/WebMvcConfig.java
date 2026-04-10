package com.example.aiplatform.tenant.internal;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
class WebMvcConfig implements WebMvcConfigurer {

    private final TenantAwareInterceptor tenantAwareInterceptor;

    WebMvcConfig(TenantAwareInterceptor tenantAwareInterceptor) {
        this.tenantAwareInterceptor = tenantAwareInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(tenantAwareInterceptor)
                .addPathPatterns("/api/**");
    }
}
