package com.digitalmoneyhouse.account.config;

import com.digitalmoneyhouse.account.client.AuthTokenClient;
import feign.RequestInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableFeignClients(basePackageClasses = AuthTokenClient.class)
public class InternalClientConfig {

    @Bean
    public RequestInterceptor authInternalToken(@Value("${internal.api-key}") String apiKey) {
        return template -> {
            if (template.url().startsWith("/internal/")) {
                template.header("X-Internal-Token", apiKey);
            }
        };
    }
}
