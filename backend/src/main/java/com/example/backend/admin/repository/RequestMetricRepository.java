package com.example.backend.admin.repository;

import com.example.backend.admin.entity.RequestMetric;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface RequestMetricRepository extends JpaRepository<RequestMetric, UUID> {

    long countByCreatedAtAfter(LocalDateTime since);

    long countByCreatedAtAfterAndStatusCodeBetween(LocalDateTime since, int minInclusive, int maxInclusive);

    long countByCreatedAtAfterAndStatusCodeGreaterThanEqual(LocalDateTime since, int minStatusCode);

    @Query(value = """
            SELECT COALESCE(AVG(duration_ms), 0),
                   COALESCE(PERCENTILE_CONT(0.95) WITHIN GROUP (ORDER BY duration_ms), 0)
            FROM request_metrics
            WHERE created_at >= :since
            """, nativeQuery = true)
    List<Object[]> findLatencySummary(@Param("since") LocalDateTime since);

    @Query(value = """
            SELECT CAST(created_at AS DATE) AS day,
                   COUNT(*) AS requests,
                   SUM(CASE WHEN status_code >= 400 THEN 1 ELSE 0 END) AS errors,
                   COALESCE(AVG(duration_ms), 0) AS avg_latency,
                   COUNT(DISTINCT user_id) AS active_users
            FROM request_metrics
            WHERE created_at >= :since
            GROUP BY CAST(created_at AS DATE)
            ORDER BY day ASC
            """, nativeQuery = true)
    List<Object[]> findDailyMetrics(@Param("since") LocalDateTime since);

    @Query(value = """
            SELECT COALESCE(country, 'Unknown') AS country,
                   COUNT(DISTINCT user_id) AS user_count,
                   COUNT(*) AS request_count
            FROM request_metrics
            WHERE created_at >= :since
            GROUP BY COALESCE(country, 'Unknown')
            ORDER BY request_count DESC
            """, nativeQuery = true)
    List<Object[]> findLocationByCountry(@Param("since") LocalDateTime since);

    @Query(value = """
            SELECT COALESCE(country, 'Unknown') AS country,
                   COALESCE(city, 'Unknown') AS city,
                   COUNT(DISTINCT user_id) AS user_count,
                   COUNT(*) AS request_count
            FROM request_metrics
            WHERE created_at >= :since
            GROUP BY COALESCE(country, 'Unknown'), COALESCE(city, 'Unknown')
            ORDER BY request_count DESC
            LIMIT 30
            """, nativeQuery = true)
    List<Object[]> findLocationByCity(@Param("since") LocalDateTime since);

    @Query(value = """
            SELECT location_source,
                   COUNT(*) AS request_count
            FROM request_metrics
            WHERE created_at >= :since
            GROUP BY location_source
            ORDER BY request_count DESC
            """, nativeQuery = true)
    List<Object[]> findLocationSourceBreakdown(@Param("since") LocalDateTime since);

    @Query(value = """
            SELECT method,
                   path_pattern,
                   COUNT(*) AS request_count,
                   SUM(CASE WHEN status_code >= 400 THEN 1 ELSE 0 END) AS error_count,
                   COALESCE(AVG(duration_ms), 0) AS avg_latency,
                   COALESCE(PERCENTILE_CONT(0.95) WITHIN GROUP (ORDER BY duration_ms), 0) AS p95_latency,
                   COALESCE(MAX(duration_ms), 0) AS max_latency
            FROM request_metrics
            WHERE created_at >= :since
            GROUP BY method, path_pattern
            ORDER BY request_count DESC
            LIMIT 50
            """, nativeQuery = true)
    List<Object[]> findEndpointPerformance(@Param("since") LocalDateTime since);
}
