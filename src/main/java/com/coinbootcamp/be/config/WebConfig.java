package com.coinbootcamp.be.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        // CORS_ALLOWED_ORIGINS 환경변수로 콤마 구분 추가 오리진을 더 허용할 수 있어요.
        // (예: 실제 appName이 확정되면 더 좁은 오리진으로 제한하고 싶을 때 사용)
        String extra = System.getenv("CORS_ALLOWED_ORIGINS");
        List<String> patterns = new ArrayList<>(Arrays.asList(CorsOrigins.DEFAULT_PATTERNS));
        if (extra != null && !extra.isBlank()) {
            for (String origin : extra.split(",")) {
                String trimmed = origin.trim();
                if (!trimmed.isEmpty()) {
                    patterns.add(trimmed);
                }
            }
        }

        registry.addMapping("/api/**")
                .allowedOriginPatterns(patterns.toArray(new String[0]))
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true);
    }
}
