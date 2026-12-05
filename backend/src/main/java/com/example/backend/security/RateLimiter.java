package com.example.backend.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;

@Component
public class RateLimiter {

    private static final int DEFAULT_MAX_ATTEMPTS = 5;
    private static final long DEFAULT_WINDOW_MILLIS = 60_000;
    private static final int DEFAULT_MAX_KEYS = 10_000;

    private record Window(int count, long windowStart) {}

    private final int maxAttempts;
    private final long windowMillis;
    private final int maxKeys;
    private final LongSupplier clock;
    private final ConcurrentHashMap<String, Window> attempts = new ConcurrentHashMap<>();
    private final AtomicLong lastCleanupMillis;
    private final Object evictionLock = new Object();

    @Autowired
    public RateLimiter() {
        this(DEFAULT_MAX_ATTEMPTS, DEFAULT_WINDOW_MILLIS, DEFAULT_MAX_KEYS, System::currentTimeMillis);
    }

    RateLimiter(int maxAttempts, long windowMillis, int maxKeys, LongSupplier clock) {
        this.maxAttempts = maxAttempts;
        this.windowMillis = windowMillis;
        this.maxKeys = maxKeys;
        this.clock = clock;
        this.lastCleanupMillis = new AtomicLong(clock.getAsLong());
    }

    public void allowOrThrow(String key) {
        String safeKey = (key == null || key.isBlank()) ? "unknown" : key;
        long now = clock.getAsLong();

        maybeCleanupExpired(now);
        if (!attempts.containsKey(safeKey) && attempts.size() >= maxKeys) {
            enforceCapacityBound(now);
        }

        Window updated = attempts.compute(safeKey, (k, existing) -> {
            if (existing == null || now - existing.windowStart() >= windowMillis) {
                return new Window(1, now);
            }
            int nextCount = existing.count() < Integer.MAX_VALUE ? existing.count() + 1 : Integer.MAX_VALUE;
            return new Window(nextCount, existing.windowStart());
        });

        if (updated.count() > maxAttempts) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many attempts, try again later");
        }
    }

    int trackedKeyCount() {
        return attempts.size();
    }

    private void maybeCleanupExpired(long now) {
        long last = lastCleanupMillis.get();
        if (now - last >= windowMillis && lastCleanupMillis.compareAndSet(last, now)) {
            attempts.entrySet().removeIf(entry -> now - entry.getValue().windowStart() >= windowMillis);
        }
    }

    private void enforceCapacityBound(long now) {
        synchronized (evictionLock) {
            attempts.entrySet().removeIf(entry -> now - entry.getValue().windowStart() >= windowMillis);
            lastCleanupMillis.set(now);

            int overflow = attempts.size() - maxKeys + 1;
            if (overflow <= 0) {
                return;
            }
            int toEvict = Math.max(overflow, Math.max(1, maxKeys / 10));
            attempts.entrySet().stream()
                    .sorted(Comparator.comparingLong(e -> e.getValue().windowStart()))
                    .limit(toEvict)
                    .map(Map.Entry::getKey)
                    .toList()
                    .forEach(attempts::remove);
        }
    }
}
