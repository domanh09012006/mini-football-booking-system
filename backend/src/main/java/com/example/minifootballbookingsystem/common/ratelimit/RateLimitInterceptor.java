package com.example.minifootballbookingsystem.common.ratelimit;

import com.example.minifootballbookingsystem.common.exception.RateLimitExceededException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Enforces {@link RateLimited} annotations on public controller methods.
 * Does not log emails, phone numbers, or cancel tokens.
 */
public class RateLimitInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(RateLimitInterceptor.class);

    private final RateLimiter rateLimiter;
    private final ClientIpResolver clientIpResolver;
    private final RateLimitProperties properties;

    public RateLimitInterceptor(
        RateLimiter rateLimiter,
        ClientIpResolver clientIpResolver,
        RateLimitProperties properties
    ) {
        this.rateLimiter = rateLimiter;
        this.clientIpResolver = clientIpResolver;
        this.properties = properties;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!properties.isEnabled() || !(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }
        RateLimited annotation = handlerMethod.getMethodAnnotation(RateLimited.class);
        if (annotation == null) {
            return true;
        }

        RateLimitRule rule = annotation.value();
        int limit = rule.limit(properties);
        if (limit < 1) {
            return true;
        }

        String clientIp = clientIpResolver.resolve(request);
        String key = rule.keyPrefix() + ":" + clientIp;
        RateLimitResult result = rateLimiter.tryConsume(key, limit, rule.window());
        if (!result.allowed()) {
            log.info("bị giới hạn: {} (ip={})", rule.keyPrefix(), ClientIpResolver.maskIp(clientIp));
            throw new RateLimitExceededException(
                RateLimitMessages.tooManyRequests(result.retryAfterSeconds()),
                result.retryAfterSeconds()
            );
        }
        return true;
    }
}
