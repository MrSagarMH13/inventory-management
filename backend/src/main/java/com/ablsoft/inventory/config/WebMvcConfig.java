package com.ablsoft.inventory.config;

import com.ablsoft.inventory.web.interceptor.RequestCorrelation;
import com.ablsoft.inventory.web.interceptor.RequestLoggingInterceptor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@EnableConfigurationProperties(CorsProperties.class)
public class WebMvcConfig implements WebMvcConfigurer {

    public static final String API_PATTERN = "/api/**";

    private final RequestLoggingInterceptor requestLoggingInterceptor;
    private final CorsProperties corsProperties;

    public WebMvcConfig(RequestLoggingInterceptor requestLoggingInterceptor, CorsProperties corsProperties) {
        this.requestLoggingInterceptor = requestLoggingInterceptor;
        this.corsProperties = corsProperties;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(requestLoggingInterceptor).addPathPatterns(API_PATTERN);
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        if (corsProperties.allowedOrigins().isEmpty()) {
            return;
        }
        registry.addMapping(API_PATTERN)
                .allowedOrigins(corsProperties.allowedOrigins().toArray(String[]::new))
                .allowedMethods("GET", "POST", "OPTIONS")
                .allowedHeaders("*")
                .exposedHeaders(RequestCorrelation.HEADER);
    }
}
