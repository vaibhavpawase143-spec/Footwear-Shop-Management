package com.footwear.saas.config;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * Thread-safe, test-only Clock implementation that utilizes ThreadLocal storage.
 * Ensures parallel tests running in separate threads never interfere with each other's time.
 */
public class TestClock extends Clock {

    private final ThreadLocal<Clock> threadClock = new ThreadLocal<>();
    private final ZoneId zone;

    public TestClock() {
        this(ZoneOffset.UTC);
    }

    public TestClock(ZoneId zone) {
        this.zone = zone;
    }

    /**
     * Pins the clock to a specific instant ONLY for the calling thread.
     */
    public void setFixed(Instant instant) {
        threadClock.set(Clock.fixed(instant, zone));
    }

    /**
     * Resets the clock to the system time for the calling thread and cleans up ThreadLocal.
     */
    public void reset() {
        threadClock.remove();
    }

    private Clock currentClock() {
        Clock c = threadClock.get();
        return (c != null) ? c : Clock.system(zone);
    }

    @Override
    public ZoneId getZone() {
        return zone;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return new TestClock(zone);
    }

    @Override
    public Instant instant() {
        return currentClock().instant();
    }
}

