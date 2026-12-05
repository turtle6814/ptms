package com.example.backend.admin.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminAnalyticsOverviewResponse {
    private int windowDays;
    private long totalUsers;
    private long newUsersInPeriod;
    private long activeUsers24h;
    private long activeUsers7d;
    private long activeUsers30d;
    private Map<String, Long> usersByRole;

    private long totalTournaments;
    private long totalEvents;
    private long activeEvents;
    private long completedEvents;
    private long totalMatches;
    private long completedMatches;
    private int activeWebSocketConnections;

    private long totalRequests;
    private long clientErrors4xx;
    private long serverErrors5xx;
    private double errorRatePercent;
    private double avgLatencyMs;
    private double p95LatencyMs;
    private List<DailyMetricResponse> requestsPerDay;
}
