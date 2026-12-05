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
public class LocationAnalyticsResponse {
    private int windowDays;
    private long totalRequests;
    private List<CountryBreakdown> byCountry;
    private List<CityBreakdown> byCity;
    private Map<String, Long> locationSourceBreakdown;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CountryBreakdown {
        private String country;
        private long userCount;
        private long requestCount;
        private double sharePercent;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CityBreakdown {
        private String country;
        private String city;
        private long userCount;
        private long requestCount;
    }
}
