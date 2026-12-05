package com.example.backend.admin.service.impl;

import com.example.backend.admin.repository.RequestMetricRepository;
import com.example.backend.admin.service.WebSocketSessionTracker;
import com.example.backend.enums.EventStatus;
import com.example.backend.enums.MatchStatus;
import com.example.backend.enums.Role;
import com.example.backend.event.repository.EventRepository;
import com.example.backend.exception.ForbiddenException;
import com.example.backend.match.repository.MatchRepository;
import com.example.backend.tournament.repository.TournamentRepository;
import com.example.backend.user.entity.User;
import com.example.backend.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AdminAnalyticsServiceImplTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final TournamentRepository tournamentRepository = mock(TournamentRepository.class);
    private final EventRepository eventRepository = mock(EventRepository.class);
    private final MatchRepository matchRepository = mock(MatchRepository.class);
    private final RequestMetricRepository requestMetricRepository = mock(RequestMetricRepository.class);
    private final WebSocketSessionTracker wsTracker = new WebSocketSessionTracker();

    private final AdminAnalyticsServiceImpl service = new AdminAnalyticsServiceImpl(
            userRepository, tournamentRepository, eventRepository, matchRepository, requestMetricRepository, wsTracker);

    private User admin;
    private User organizer;

    @BeforeEach
    void setUp() {
        admin = User.builder().id(UUID.randomUUID()).username("admin").role(Role.ADMIN).build();
        organizer = User.builder().id(UUID.randomUUID()).username("org").role(Role.ORGANIZER).build();
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(userRepository.findByUsername("org")).thenReturn(Optional.of(organizer));
    }

    @Test
    void rejectsNonAdminUsers() {
        assertThrows(ForbiddenException.class, () -> service.getOverview(7, "org"));
        assertThrows(ForbiddenException.class, () -> service.getLocations(7, "org"));
        assertThrows(ForbiddenException.class, () -> service.getEndpointPerformance(7, "org"));
    }

    @Test
    void aggregatesOverviewAndClampsWindowDays() {
        when(userRepository.count()).thenReturn(20L);
        when(userRepository.countByCreatedAtAfter(any())).thenReturn(4L);
        when(userRepository.countByLastActiveAtAfter(any())).thenReturn(5L);
        when(userRepository.countByRole(any())).thenReturn(5L);
        when(tournamentRepository.count()).thenReturn(3L);
        when(eventRepository.count()).thenReturn(6L);
        when(eventRepository.countByStatus(EventStatus.COMPLETED)).thenReturn(2L);
        when(matchRepository.countByStatusNot(MatchStatus.SKIPPED)).thenReturn(40L);
        when(matchRepository.countByStatusIn(any())).thenReturn(30L);

        when(requestMetricRepository.countByCreatedAtAfter(any())).thenReturn(100L);
        when(requestMetricRepository.countByCreatedAtAfterAndStatusCodeBetween(any(), eq(400), eq(499))).thenReturn(3L);
        when(requestMetricRepository.countByCreatedAtAfterAndStatusCodeGreaterThanEqual(any(), eq(500))).thenReturn(2L);
        when(requestMetricRepository.findLatencySummary(any()))
                .thenReturn(Collections.singletonList(new Object[]{12.345, 45.678}));
        when(requestMetricRepository.findDailyMetrics(any()))
                .thenReturn(Collections.singletonList(new Object[]{LocalDate.of(2026, 12, 5), 100L, 5L, 12.3, 6L}));

        var overview = service.getOverview(365, "admin");

        assertEquals(90, overview.getWindowDays());
        assertEquals(20L, overview.getTotalUsers());
        assertEquals(4L, overview.getActiveEvents());
        assertEquals(5.0, overview.getErrorRatePercent());
        assertEquals(12.35, overview.getAvgLatencyMs());
        assertEquals(45.68, overview.getP95LatencyMs());
        assertEquals(1, overview.getRequestsPerDay().size());
    }

    @Test
    void computesLocationSharesAndEndpointErrorRates() {
        when(requestMetricRepository.countByCreatedAtAfter(any())).thenReturn(50L);
        when(requestMetricRepository.findLocationByCountry(any()))
                .thenReturn(List.of(new Object[]{"Vietnam", 3L, 40L}, new Object[]{"Local", 1L, 10L}));
        when(requestMetricRepository.findLocationByCity(any()))
                .thenReturn(Collections.singletonList(new Object[]{"Vietnam", "Ho Chi Minh City", 3L, 40L}));
        when(requestMetricRepository.findLocationSourceBreakdown(any()))
                .thenReturn(Collections.singletonList(new Object[]{"USER_PROFILE", 40L}));
        when(requestMetricRepository.findEndpointPerformance(any()))
                .thenReturn(Collections.singletonList(new Object[]{"GET", "/api/v1/events/{id}", 20L, 1L, 10.5, 25.0, 40L}));

        var loc = service.getLocations(7, "admin");
        assertEquals(80.0, loc.getByCountry().get(0).getSharePercent());
        assertEquals(1, loc.getByCity().size());

        var eps = service.getEndpointPerformance(7, "admin");
        assertEquals(1, eps.size());
        assertEquals(5.0, eps.get(0).getErrorRatePercent());
    }
}
