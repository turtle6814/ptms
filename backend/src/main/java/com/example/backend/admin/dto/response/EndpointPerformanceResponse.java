package com.example.backend.admin.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EndpointPerformanceResponse {
    private String method;
    private String pathPattern;
    private long requestCount;
    private long errorCount;
    private double errorRatePercent;
    private double avgLatencyMs;
    private double p95LatencyMs;
    private long maxLatencyMs;
}
