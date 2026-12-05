package com.example.backend.admin.service.impl;

import com.example.backend.admin.dto.response.AdminAnalyticsOverviewResponse;
import com.example.backend.admin.dto.response.DailyMetricResponse;
import com.example.backend.admin.dto.response.EndpointPerformanceResponse;
import com.example.backend.admin.dto.response.LocationAnalyticsResponse;
import com.example.backend.admin.repository.RequestMetricRepository;
import com.example.backend.admin.service.AdminAnalyticsService;
import com.example.backend.admin.service.WebSocketSessionTracker;
import com.example.backend.enums.EventStatus;
import com.example.backend.enums.MatchStatus;
import com.example.backend.enums.Role;
import com.example.backend.event.repository.EventRepository;
import com.example.backend.exception.ForbiddenException;
import com.example.backend.exception.NotFoundException;
import com.example.backend.match.repository.MatchRepository;
import com.example.backend.tournament.repository.TournamentRepository;
import com.example.backend.user.entity.User;
import com.example.backend.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AdminAnalyticsServiceImpl implements AdminAnalyticsService {

    private static final int MIN_DAYS = 1;
    private static final int MAX_DAYS = 90;
    private static final Set<MatchStatus> PLAYED_STATUSES = Set.of(
            MatchStatus.COMPLETED, MatchStatus.FORFEIT, MatchStatus.WALKOVER);

    private final UserRepository userRepository;
    private final TournamentRepository tournamentRepository;
    private final EventRepository eventRepository;
    private final MatchRepository matchRepository;
    private final RequestMetricRepository requestMetricRepository;
    private final WebSocketSessionTracker webSocketSessionTracker;

    @Override
    @Transactional(readOnly = true)
    public AdminAnalyticsOverviewResponse getOverview(int days, String actingUsername) {
        requireAdmin(actingUsername);
        int windowDays = clampDays(days);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime since = now.minusDays(windowDays);

        Map<String, Long> usersByRole = new LinkedHashMap<>();
        for (Role role : Role.values()) {
            usersByRole.put(role.name(), userRepository.countByRole(role));
        }

        long totalEvents = eventRepository.count();
        long completedEvents = eventRepository.countByStatus(EventStatus.COMPLETED);
        long activeEvents = Math.max(0, totalEvents - completedEvents);

        long totalRequests = requestMetricRepository.countByCreatedAtAfter(since);
        long clientErrors = requestMetricRepository.countByCreatedAtAfterAndStatusCodeBetween(since, 400, 499);
        long serverErrors = requestMetricRepository.countByCreatedAtAfterAndStatusCodeGreaterThanEqual(since, 500);
        double errorRate = totalRequests > 0
                ? round2(((double) (clientErrors + serverErrors) / totalRequests) * 100.0)
                : 0.0;

        double avgLatency = 0.0;
        double p95Latency = 0.0;
        List<Object[]> latencyRows = requestMetricRepository.findLatencySummary(since);
        if (!latencyRows.isEmpty() && latencyRows.get(0) != null) {
            Object[] row = latencyRows.get(0);
            avgLatency = round2(toDouble(row[0]));
            p95Latency = round2(toDouble(row[1]));
        }

        List<DailyMetricResponse> dailyMetrics = requestMetricRepository.findDailyMetrics(since).stream()
                .map(row -> DailyMetricResponse.builder()
                        .date(toLocalDate(row[0]))
                        .requests(toLong(row[1]))
                        .errors(toLong(row[2]))
                        .avgLatencyMs(round2(toDouble(row[3])))
                        .uniqueActiveUsers(toLong(row[4]))
                        .build())
                .toList();

        return AdminAnalyticsOverviewResponse.builder()
                .windowDays(windowDays)
                .totalUsers(userRepository.count())
                .newUsersInPeriod(userRepository.countByCreatedAtAfter(since))
                .activeUsers24h(userRepository.countByLastActiveAtAfter(now.minusHours(24)))
                .activeUsers7d(userRepository.countByLastActiveAtAfter(now.minusDays(7)))
                .activeUsers30d(userRepository.countByLastActiveAtAfter(now.minusDays(30)))
                .usersByRole(usersByRole)
                .totalTournaments(tournamentRepository.count())
                .totalEvents(totalEvents)
                .activeEvents(activeEvents)
                .completedEvents(completedEvents)
                .totalMatches(matchRepository.countByStatusNot(MatchStatus.SKIPPED))
                .completedMatches(matchRepository.countByStatusIn(PLAYED_STATUSES))
                .activeWebSocketConnections(webSocketSessionTracker.getActiveConnectionCount())
                .totalRequests(totalRequests)
                .clientErrors4xx(clientErrors)
                .serverErrors5xx(serverErrors)
                .errorRatePercent(errorRate)
                .avgLatencyMs(avgLatency)
                .p95LatencyMs(p95Latency)
                .requestsPerDay(dailyMetrics)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public LocationAnalyticsResponse getLocations(int days, String actingUsername) {
        requireAdmin(actingUsername);
        int windowDays = clampDays(days);
        LocalDateTime since = LocalDateTime.now().minusDays(windowDays);

        long totalRequests = requestMetricRepository.countByCreatedAtAfter(since);

        List<LocationAnalyticsResponse.CountryBreakdown> byCountry = requestMetricRepository
                .findLocationByCountry(since).stream()
                .map(row -> {
                    long reqCount = toLong(row[2]);
                    double share = totalRequests > 0 ? round2(((double) reqCount / totalRequests) * 100.0) : 0.0;
                    return LocationAnalyticsResponse.CountryBreakdown.builder()
                            .country(String.valueOf(row[0]))
                            .userCount(toLong(row[1]))
                            .requestCount(reqCount)
                            .sharePercent(share)
                            .build();
                })
                .toList();

        List<LocationAnalyticsResponse.CityBreakdown> byCity = requestMetricRepository
                .findLocationByCity(since).stream()
                .map(row -> LocationAnalyticsResponse.CityBreakdown.builder()
                        .country(String.valueOf(row[0]))
                        .city(String.valueOf(row[1]))
                        .userCount(toLong(row[2]))
                        .requestCount(toLong(row[3]))
                        .build())
                .toList();

        Map<String, Long> sourceBreakdown = new LinkedHashMap<>();
        for (Object[] row : requestMetricRepository.findLocationSourceBreakdown(since)) {
            sourceBreakdown.put(String.valueOf(row[0]), toLong(row[1]));
        }

        return LocationAnalyticsResponse.builder()
                .windowDays(windowDays)
                .totalRequests(totalRequests)
                .byCountry(byCountry)
                .byCity(byCity)
                .locationSourceBreakdown(sourceBreakdown)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<EndpointPerformanceResponse> getEndpointPerformance(int days, String actingUsername) {
        requireAdmin(actingUsername);
        int windowDays = clampDays(days);
        LocalDateTime since = LocalDateTime.now().minusDays(windowDays);

        return requestMetricRepository.findEndpointPerformance(since).stream()
                .map(row -> {
                    long reqCount = toLong(row[2]);
                    long errCount = toLong(row[3]);
                    double errRate = reqCount > 0 ? round2(((double) errCount / reqCount) * 100.0) : 0.0;
                    return EndpointPerformanceResponse.builder()
                            .method(String.valueOf(row[0]))
                            .pathPattern(String.valueOf(row[1]))
                            .requestCount(reqCount)
                            .errorCount(errCount)
                            .errorRatePercent(errRate)
                            .avgLatencyMs(round2(toDouble(row[4])))
                            .p95LatencyMs(round2(toDouble(row[5])))
                            .maxLatencyMs(toLong(row[6]))
                            .build();
                })
                .toList();
    }

    private void requireAdmin(String username) {
        User actor = userRepository.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("User not found"));
        if (actor.getRole() != Role.ADMIN) {
            throw new ForbiddenException("Only admins can access analytics");
        }
    }

    private int clampDays(int days) {
        return Math.min(Math.max(days, MIN_DAYS), MAX_DAYS);
    }

    private long toLong(Object value) {
        return value instanceof Number n ? n.longValue() : 0L;
    }

    private double toDouble(Object value) {
        return value instanceof Number n ? n.doubleValue() : 0.0;
    }

    private LocalDate toLocalDate(Object value) {
        if (value instanceof LocalDate ld) {
            return ld;
        }
        if (value instanceof Date sqlDate) {
            return sqlDate.toLocalDate();
        }
        return LocalDate.parse(String.valueOf(value));
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
