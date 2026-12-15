package com.example.minifootballbookingsystem.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * CORS properties bound from {@code app.cors}.
 */
@ConfigurationProperties(prefix = "app.cors")
public class CorsProperties {

    private String allowedOrigin = "http://localhost:5173";

    public String getAllowedOrigin() {
        return allowedOrigin;
    }

    public void setAllowedOrigin(String allowedOrigin) {
        this.allowedOrigin = allowedOrigin;
    }
}
