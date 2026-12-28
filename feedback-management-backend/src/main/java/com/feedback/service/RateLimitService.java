package com.feedback.service;

import com.feedback.config.AppProperties;
import com.feedback.exception.RateLimitExceededException;
import org.springframework.stereotype.Service;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Simple fixed-window in-memory rate limiter for public (unauthenticated) feedback endpoints.
 * For multi-instance deployments, replace the map with a shared store such as Redis.
 */
@Service
public class RateLimitService {

    private static final long WINDOW_MS = 60_000L;
    private static final int CLEANUP_THRESHOLD = 10_000;

    private final int limitPerMinute;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final AtomicLong requestCounter = new AtomicLong();

    public RateLimitService(AppProperties properties) {
        this.limitPerMinute = Math.max(properties.getRateLimit().getPublicRequestsPerMinute(), 1);
    }

    public void checkPublicLimit(String clientIp) {
        String key = clientIp == null || clientIp.isBlank() ? "unknown" : clientIp;
        long now = System.currentTimeMillis();

        Window window = windows.compute(key, (k, existing) -> {
            if (existing == null || now - existing.start >= WINDOW_MS) {
                return new Window(now);
            }
            existing.count++;
            return existing;
        });

        if (requestCounter.incrementAndGet() % 1000 == 0 && windows.size() > CLEANUP_THRESHOLD) {
            windows.entrySet().removeIf(entry -> now - entry.getValue().start >= WINDOW_MS);
        }

        if (window.count > limitPerMinute) {
            throw new RateLimitExceededException("Too many requests. Please wait a minute and try again.");
        }
    }

    private static final class Window {
        private final long start;
        private int count = 1;

        private Window(long start) {
            this.start = start;
        }
    }
}
