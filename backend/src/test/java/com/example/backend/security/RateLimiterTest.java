package com.example.backend.security;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimiterTest {

    @Test
    void enforcesWindowLimitAndResetsAfterWindowExpires() {
        AtomicLong clock = new AtomicLong(1_000L);
        RateLimiter limiter = new RateLimiter(5, 60_000L, 100, clock::get);

        for (int i = 0; i < 5; i++) {
            assertDoesNotThrow(() -> limiter.allowOrThrow("login:ip:203.0.113.1"));
        }

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> limiter.allowOrThrow("login:ip:203.0.113.1"));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatusCode());

        // Separate key namespace is unaffected
        assertDoesNotThrow(() -> limiter.allowOrThrow("signup:ip:203.0.113.1"));

        // After the window elapses, the key resets cleanly
        clock.addAndGet(60_000L);
        assertDoesNotThrow(() -> limiter.allowOrThrow("login:ip:203.0.113.1"));
    }

    @Test
    void allowsExactLimitUnderConcurrentRequests() throws Exception {
        AtomicLong clock = new AtomicLong(10_000L);
        RateLimiter limiter = new RateLimiter(5, 60_000L, 100, clock::get);

        int threads = 20;
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Callable<Boolean>> tasks = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                tasks.add(() -> {
                    ready.countDown();
                    start.await();
                    try {
                        limiter.allowOrThrow("login:ip:198.51.100.7");
                        return true;
                    } catch (ResponseStatusException e) {
                        assertEquals(HttpStatus.TOO_MANY_REQUESTS, e.getStatusCode());
                        return false;
                    }
                });
            }

            List<Future<Boolean>> futures = new ArrayList<>();
            for (Callable<Boolean> task : tasks) {
                futures.add(pool.submit(task));
            }
            ready.await();
            start.countDown();

            long allowedCount = 0;
            for (Future<Boolean> future : futures) {
                if (future.get()) {
                    allowedCount++;
                }
            }
            assertEquals(5, allowedCount, "Exactly maxAttempts requests should pass under concurrency");
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void evictsExpiredAndCapsTrackedKeysUnderFlood() {
        AtomicLong clock = new AtomicLong(1_000L);
        int maxKeys = 50;
        RateLimiter limiter = new RateLimiter(5, 60_000L, maxKeys, clock::get);

        // Flood unique keys inside a single window: tracked size must stay bounded
        for (int i = 0; i < 200; i++) {
            clock.addAndGet(1);
            limiter.allowOrThrow("login:ip:10.0.0." + i);
            assertTrue(limiter.trackedKeyCount() <= maxKeys,
                    "Tracked keys exceeded maxKeys bound: " + limiter.trackedKeyCount());
        }

        // Advance past window: expired entries are swept on the next call
        clock.addAndGet(60_001L);
        limiter.allowOrThrow("login:ip:fresh");
        assertEquals(1, limiter.trackedKeyCount());
    }
}
