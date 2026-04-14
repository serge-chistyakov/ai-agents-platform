package com.example.aiplatform.shared.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Конфигурация Studio UI и CORS.
 *
 * <p>Встроенная Studio доступна по адресу {@code /studio}.
 *
 * <p>CORS разрешён для всех origins на {@code /api/**} — это нужно для подключения
 * внешних инструментов (spring-ai-alibaba-admin, Postman, пользовательские дашборды).
 */
@Configuration
public class StudioConfig implements WebMvcConfigurer {

    /** Перенаправляет /studio → /studio.html и /chatui → /chatui/index.html. */
    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addRedirectViewController("/studio", "/studio.html");
        registry.addRedirectViewController("/chatui", "/chatui/index.html");
        registry.addRedirectViewController("/chatui/", "/chatui/index.html");
    }

    /** Явно регистрируем /static/** на случай нестандартных конфигураций. */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/studio.html")
                .addResourceLocations("classpath:/static/");
    }

    /**
     * CORS для REST API.
     * Разрешает запросы со стороны spring-ai-alibaba-admin (localhost:*)
     * и любых внешних инструментов в режиме разработки.
     *
     * <p>В production следует сузить allowedOriginPatterns до конкретных адресов.
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH")
                .allowedHeaders("*")
                .exposedHeaders("Location")
                .maxAge(3600);
    }
}
