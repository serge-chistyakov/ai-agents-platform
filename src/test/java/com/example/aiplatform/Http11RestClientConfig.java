package com.example.aiplatform;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;

/**
 * Forces HTTP/1.1 for all Spring AI HTTP calls in tests.
 * WireMock standalone (Jetty 11) receives HTTP/2 upgrade requests from the JDK HttpClient
 * and responds with RST_STREAM, causing test failures. HTTP/1.1 avoids this entirely.
 */
@TestConfiguration
public class Http11RestClientConfig {

    @Bean
    @Primary
    public RestClient.Builder http11RestClientBuilder() {
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .build();
        return RestClient.builder()
                .requestFactory(new JdkClientHttpRequestFactory(httpClient));
    }
}
