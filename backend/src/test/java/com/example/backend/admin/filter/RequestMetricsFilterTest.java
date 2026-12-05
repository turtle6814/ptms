package com.example.backend.admin.filter;

import com.example.backend.admin.service.RequestMetricRecorder;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.web.servlet.HandlerMapping;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class RequestMetricsFilterTest {

    private final RequestMetricRecorder recorder = mock(RequestMetricRecorder.class);
    private final RequestMetricsFilter filter = new RequestMetricsFilter(recorder);

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void recordsMatchedRoutePatternAndAuthenticatedUsername() throws Exception {
        var principal = new User("alice", "pw", List.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/events/123");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = (req, res) -> {
            req.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/api/v1/events/{id}");
            ((MockHttpServletResponse) res).setStatus(200);
        };

        filter.doFilter(request, response, chain);

        verify(recorder).record(eq(request), eq("GET"), eq("/api/v1/events/{id}"), eq(200), anyInt(), eq("alice"));
    }

    @Test
    void skipsAdminAnalyticsEndpointsAndPreflights() throws Exception {
        MockHttpServletRequest analyticsReq = new MockHttpServletRequest("GET", "/api/v1/admin/analytics/overview");
        MockHttpServletRequest optionsReq = new MockHttpServletRequest("OPTIONS", "/api/v1/tournaments");
        MockHttpServletRequest staticReq = new MockHttpServletRequest("GET", "/assets/index.js");

        filter.doFilter(analyticsReq, new MockHttpServletResponse(), (req, res) -> {});
        filter.doFilter(optionsReq, new MockHttpServletResponse(), (req, res) -> {});
        filter.doFilter(staticReq, new MockHttpServletResponse(), (req, res) -> {});

        verify(recorder, never()).record(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), anyInt(), anyInt(), org.mockito.ArgumentMatchers.any());
    }
}
