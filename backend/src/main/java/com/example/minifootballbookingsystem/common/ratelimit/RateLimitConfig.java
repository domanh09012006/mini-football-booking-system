package com.example.minifootballbookingsystem.common.ratelimit;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Registers rate-limiter beans and attaches {@link RateLimitInterceptor} to MVC endpoints.
 */
@Configuration
public class RateLimitConfig implements WebMvcConfigurer {

    private final RateLimitProperties properties;
    private final Clock clock;

    public RateLimitConfig(RateLimitProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    @Bean
    public RateLimiter rateLimiter() {
        int maxKeys = Math.max(1, properties.getMaxKeys());
        return new RateLimiter(clock, maxKeys, RateLimiter.DEFAULT_CLEANUP_EVERY_CALLS);
    }

    @Bean
    public ClientIpResolver clientIpResolver() {
        return new ClientIpResolver(properties.getTrustedProxies());
    }

    @Bean
    public RateLimitInterceptor rateLimitInterceptor(RateLimiter rateLimiter, ClientIpResolver clientIpResolver) {
        return new RateLimitInterceptor(rateLimiter, clientIpResolver, properties);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(rateLimitInterceptor(rateLimiter(), clientIpResolver()))
            .addPathPatterns("/api/**");
    }
}
