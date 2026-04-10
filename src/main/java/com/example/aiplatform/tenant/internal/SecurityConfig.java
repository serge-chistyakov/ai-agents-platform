package com.example.aiplatform.tenant.internal;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@EnableWebSecurity
class SecurityConfig {

    /**
     * Single-tenant: все запросы разрешены, CSRF отключён.
     * Используется для локальной разработки и тестирования.
     */
    @Configuration
    @ConditionalOnProperty(name = "app.tenant.mode", havingValue = "single")
    static class SingleTenantSecurityConfig {

        @Bean
        SecurityFilterChain singleTenantFilterChain(HttpSecurity http) throws Exception {
            return http
                    .csrf(AbstractHttpConfigurer::disable)
                    .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                    .authorizeHttpRequests(auth -> auth
                            .requestMatchers("/actuator/**", "/api-docs/**", "/swagger-ui/**").permitAll()
                            .anyRequest().permitAll()
                    )
                    .build();
        }
    }

    /**
     * Multi-tenant: JWT-авторизация обязательна, CSRF отключён (stateless API).
     */
    @Configuration
    @ConditionalOnProperty(name = "app.tenant.mode", havingValue = "multi")
    static class MultiTenantSecurityConfig {

        private final MultiTenantFilter multiTenantFilter;

        MultiTenantSecurityConfig(MultiTenantFilter multiTenantFilter) {
            this.multiTenantFilter = multiTenantFilter;
        }

        @Bean
        SecurityFilterChain multiTenantFilterChain(HttpSecurity http) throws Exception {
            return http
                    .csrf(AbstractHttpConfigurer::disable)
                    .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                    .authorizeHttpRequests(auth -> auth
                            .requestMatchers("/actuator/health/**", "/api-docs/**", "/swagger-ui/**").permitAll()
                            .anyRequest().authenticated()
                    )
                    .addFilterBefore(multiTenantFilter,
                            org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter.class)
                    .build();
        }
    }
}
