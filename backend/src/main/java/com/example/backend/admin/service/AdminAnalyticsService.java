package com.example.backend.admin.service;

import com.example.backend.admin.dto.response.AdminAnalyticsOverviewResponse;
import com.example.backend.admin.dto.response.EndpointPerformanceResponse;
import com.example.backend.admin.dto.response.LocationAnalyticsResponse;

import java.util.List;

public interface AdminAnalyticsService {
    AdminAnalyticsOverviewResponse getOverview(int days, String actingUsername);

    LocationAnalyticsResponse getLocations(int days, String actingUsername);

    List<EndpointPerformanceResponse> getEndpointPerformance(int days, String actingUsername);
}
