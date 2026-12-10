package com.footwear.saas.modules.pos.security;

import com.footwear.saas.common.ratelimit.RateLimitStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Application-level rate limiter for public invoice endpoints.
 * Protects invoice JSON, PDF, and QR endpoints under a shared per-client-IP quota.
 */
@Component
public class PublicInvoiceRateLimiter {

    private static final Logger log = LoggerFactory.getLogger(PublicInvoiceRateLimiter.class);
    private static final String KEY_PREFIX = "pub_inv:";

    private final RateLimitStore rateLimitStore;
    private final boolean enabled;
    private final int requestsPerMinute;
    private final long windowSeconds;

    public PublicInvoiceRateLimiter(
            RateLimitStore rateLimitStore,
            @Value("${app.security.public-invoice-rate-limit.enabled:true}") boolean enabled,
            @Value("${app.security.public-invoice-rate-limit.requests-per-minute:60}") int requestsPerMinute,
            @Value("${app.security.public-invoice-rate-limit.window-seconds:60}") long windowSeconds
    ) {
        this.rateLimitStore = rateLimitStore;
        this.enabled = enabled;
        this.requestsPerMinute = requestsPerMinute;
        this.windowSeconds = windowSeconds;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public int getRequestsPerMinute() {
        return requestsPerMinute;
    }

    public long getWindowSeconds() {
        return windowSeconds;
    }

    public boolean tryAcquire(String clientIp) {
        if (!enabled) {
            return true;
        }
        String key = KEY_PREFIX + clientIp;
        boolean allowed = rateLimitStore.tryAcquire(key, requestsPerMinute, windowSeconds);
        if (!allowed) {
            log.warn("Public invoice rate limit exceeded for client IP {}", clientIp);
        }
        return allowed;
    }

    public long getRetryAfterSeconds(String clientIp) {
        String key = KEY_PREFIX + clientIp;
        return rateLimitStore.getRetryAfterSeconds(key, windowSeconds);
    }

    public void resetIp(String clientIp) {
        rateLimitStore.reset(KEY_PREFIX + clientIp);
    }

    public void resetAll() {
        rateLimitStore.clear();
    }
}

