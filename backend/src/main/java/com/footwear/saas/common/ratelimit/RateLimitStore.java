package com.footwear.saas.common.ratelimit;

/**
 * Common abstraction for rate-limit quota tracking.
 * Provides atomic token/request acquisition, retry estimation, and key resets.
 */
public interface RateLimitStore {

    /**
     * Attempts to acquire one request token for the specified key within the sliding window.
     *
     * @param key           Unique rate limit key (e.g. client IP or composite identifier)
     * @param maxRequests   Maximum allowed requests in the window
     * @param windowSeconds Duration of the rate limit window in seconds
     * @return true if request is permitted; false if rate limit is exceeded
     */
    boolean tryAcquire(String key, int maxRequests, long windowSeconds);

    /**
     * Calculates the remaining seconds until at least one request token becomes available.
     *
     * @param key           Unique rate limit key
     * @param windowSeconds Duration of the rate limit window in seconds
     * @return Retry-After duration in seconds (minimum 1 second if limited; 0 if not limited)
     */
    long getRetryAfterSeconds(String key, long windowSeconds);

    /**
     * Resets rate limit counters for a specific key.
     *
     * @param key Unique rate limit key
     */
    void reset(String key);

    /**
     * Clears all tracked rate limit keys and timestamps.
     */
    void clear();

    /**
     * Returns the current number of tracked client keys in the store.
     *
     * @return current count of tracked keys
     */
    int getTrackedKeyCount();
}

