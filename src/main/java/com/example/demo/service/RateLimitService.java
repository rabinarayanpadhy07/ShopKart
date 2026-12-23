package com.example.demo.service;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Simple in-memory fixed-window rate limiter for auth endpoints
 * (login, Google login, registration) to blunt credential-stuffing
 * and registration-spam attempts. Single-instance only - if this
 * service is ever horizontally scaled, back this with Redis instead.
 */
@Service
public class RateLimitService {

    private record Window(AtomicInteger count, long windowStartEpochSeconds, int windowSeconds) {}

    private static final int MAX_ENTRIES = 10_000;
    private static final long SWEEP_INTERVAL_SECONDS = 60L;

    private final ConcurrentHashMap<String, Window> attempts = new ConcurrentHashMap<>();
    private volatile long lastSweepEpochSeconds = 0L;

    /**
     * @param key         identifies the caller+action, e.g. "login:203.0.113.4"
     * @param maxAttempts allowed attempts per window
     * @param windowSeconds window length in seconds
     * @return true if the attempt is allowed, false if the caller should be rejected (HTTP 429)
     */
    public boolean tryAcquire(String key, int maxAttempts, int windowSeconds) {
        long now = Instant.now().getEpochSecond();
        if (attempts.size() >= MAX_ENTRIES || now - lastSweepEpochSeconds >= SWEEP_INTERVAL_SECONDS) {
            sweepExpired(now);
        }
        Window window = attempts.compute(key, (k, existing) -> {
            if (existing == null || now - existing.windowStartEpochSeconds() >= existing.windowSeconds()) {
                return new Window(new AtomicInteger(1), now, windowSeconds);
            }
            existing.count().incrementAndGet();
            return existing;
        });
        return window.count().get() <= maxAttempts;
    }

    private void sweepExpired(long now) {
        lastSweepEpochSeconds = now;
        attempts.entrySet().removeIf(entry -> {
            Window w = entry.getValue();
            return now - w.windowStartEpochSeconds() >= w.windowSeconds();
        });
    }

    /** Test-only hook to reset all counters between test cases sharing the Spring context. */
    public void clearAll() {
        attempts.clear();
    }
}
