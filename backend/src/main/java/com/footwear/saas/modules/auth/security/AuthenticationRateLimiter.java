package com.footwear.saas.modules.auth.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class AuthenticationRateLimiter {

    private static final Logger log = LoggerFactory.getLogger(AuthenticationRateLimiter.class);

    public enum ActionType {
        LOGIN(10, 60), // 10 attempts per 60 seconds
        SUPER_ADMIN_LOGIN(3, 300), // 3 attempts per 5 minutes (Privileged Protection)
        REGISTER(10, 60), // 10 attempts per 60 seconds
        FORGOT_PASSWORD(5, 60), // 5 attempts per 60 seconds
        RESET_PASSWORD(5, 60), // 5 attempts per 60 seconds
        VERIFY_EMAIL(10, 60), // 10 attempts per 60 seconds
        RESEND_VERIFICATION(5, 60), // 5 attempts per 60 seconds
        ONBOARD_TENANT(5, 60), // 5 attempts per 60 seconds (Tenant Onboarding)
        LICENSE_ACTIVATE(5, 60), // 5 attempts per 60 seconds (License Activation)
        LICENSE_PAYMENT_SUBMIT(5, 60), // 5 attempts per 60 seconds (Payment Submission)
        ACCEPT_INVITATION(5, 60); // 5 attempts per 60 seconds (Staff Invitation Acceptance)

        private final int maxAttempts;
        private final long windowSeconds;

        ActionType(int maxAttempts, long windowSeconds) {
            this.maxAttempts = maxAttempts;
            this.windowSeconds = windowSeconds;
        }

        public int getMaxAttempts() {
            return maxAttempts;
        }

        public long getWindowSeconds() {
            return windowSeconds;
        }
    }

    private final Map<String, Deque<Long>> requestLog = new ConcurrentHashMap<>();

    public synchronized boolean tryAcquire(String clientIp, ActionType actionType) {
        String key = clientIp + ":" + actionType.name();
        long now = Instant.now().getEpochSecond();
        long windowStart = now - actionType.getWindowSeconds();

        Deque<Long> timestamps = requestLog.computeIfAbsent(key, k -> new ArrayDeque<>());

        // Evict expired timestamps outside window
        while (!timestamps.isEmpty() && timestamps.peekFirst() <= windowStart) {
            timestamps.pollFirst();
        }

        if (timestamps.size() >= actionType.getMaxAttempts()) {
            log.warn("Rate limit exceeded for IP {} on action {}. Attempts: {}/{}",
                    clientIp, actionType.name(), timestamps.size(), actionType.getMaxAttempts());
            return false;
        }

        timestamps.addLast(now);
        return true;
    }

    public synchronized long getRetryAfterSeconds(String clientIp, ActionType actionType) {
        String key = clientIp + ":" + actionType.name();
        long now = Instant.now().getEpochSecond();
        long windowStart = now - actionType.getWindowSeconds();

        Deque<Long> timestamps = requestLog.get(key);
        if (timestamps == null || timestamps.isEmpty()) {
            return 0;
        }

        Long oldest = timestamps.peekFirst();
        if (oldest == null || oldest <= windowStart) {
            return 0;
        }

        return Math.max(1, (oldest + actionType.getWindowSeconds()) - now);
    }

    public synchronized void resetAll() {
        requestLog.clear();
    }

    public synchronized void resetIp(String clientIp) {
        requestLog.keySet().removeIf(k -> k.startsWith(clientIp + ":"));
    }
}
