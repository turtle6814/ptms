package com.example.backend.admin.service;

import com.example.backend.admin.entity.RequestMetric;
import com.example.backend.admin.repository.RequestMetricRepository;
import com.example.backend.user.entity.User;
import com.example.backend.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class RequestMetricRecorder {

    private static final long LAST_ACTIVE_THROTTLE_MILLIS = 60_000L;
    private static final int MAX_THROTTLE_CACHE_SIZE = 10_000;

    private final RequestMetricRepository requestMetricRepository;
    private final UserRepository userRepository;
    private final ConcurrentHashMap<UUID, Long> lastTouchedMillis = new ConcurrentHashMap<>();

    @Transactional
    public void record(HttpServletRequest request, String method, String pathPattern,
                       int statusCode, int durationMs, String authenticatedUsername) {
        try {
            User user = authenticatedUsername != null
                    ? userRepository.findByUsername(authenticatedUsername).orElse(null)
                    : null;

            LocationResolver.ResolvedLocation location = LocationResolver.resolve(request, user);
            LocalDateTime now = LocalDateTime.now();

            RequestMetric metric = RequestMetric.builder()
                    .method(truncate(method, 10))
                    .pathPattern(truncate(pathPattern, 255))
                    .statusCode(statusCode)
                    .durationMs(Math.max(durationMs, 0))
                    .user(user)
                    .country(location.country())
                    .city(location.city())
                    .locationSource(location.source())
                    .createdAt(now)
                    .build();

            requestMetricRepository.save(metric);

            if (user != null) {
                touchLastActiveIfStale(user.getId(), now);
            }
        } catch (Exception ex) {
            log.debug("Failed to record request metric for {} {}: {}", method, pathPattern, ex.getMessage());
        }
    }

    private void touchLastActiveIfStale(UUID userId, LocalDateTime now) {
        long nowMillis = System.currentTimeMillis();
        if (lastTouchedMillis.size() > MAX_THROTTLE_CACHE_SIZE) {
            lastTouchedMillis.clear();
        }
        Long previous = lastTouchedMillis.get(userId);
        if (previous == null || nowMillis - previous >= LAST_ACTIVE_THROTTLE_MILLIS) {
            lastTouchedMillis.put(userId, nowMillis);
            userRepository.touchLastActiveAt(userId, now);
        }
    }

    private String truncate(String value, int maxLen) {
        if (value == null) {
            return "";
        }
        return value.length() > maxLen ? value.substring(0, maxLen) : value;
    }
}
