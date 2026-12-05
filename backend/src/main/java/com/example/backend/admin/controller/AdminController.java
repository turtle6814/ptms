package com.example.backend.admin.controller;

import com.example.backend.admin.dto.response.AdminAnalyticsOverviewResponse;
import com.example.backend.admin.dto.response.EndpointPerformanceResponse;
import com.example.backend.admin.dto.response.LocationAnalyticsResponse;
import com.example.backend.admin.service.AdminAnalyticsService;
import com.example.backend.dto.ApiResponse;
import com.example.backend.dto.PageResponse;
import com.example.backend.enums.Role;
import com.example.backend.user.dto.request.UpdateRoleRequest;
import com.example.backend.user.dto.response.UserResponse;
import com.example.backend.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminController {

    private final UserService userService;
    private final AdminAnalyticsService adminAnalyticsService;

    @GetMapping("/users")
    public ResponseEntity<ApiResponse<PageResponse<UserResponse>>> getUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) String search,
            Authentication authentication) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);
        PageRequest pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(ApiResponse.success(
                userService.getUsers(role, search, pageable, authentication.getName())));
    }

    @PatchMapping("/users/{id}/role")
    public ResponseEntity<ApiResponse<UserResponse>> updateUserRole(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateRoleRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.success(
                userService.updateRole(id, request.getRole(), authentication.getName())));
    }

    @GetMapping("/analytics/overview")
    public ResponseEntity<ApiResponse<AdminAnalyticsOverviewResponse>> getAnalyticsOverview(
            @RequestParam(defaultValue = "30") int days,
            Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.success(
                adminAnalyticsService.getOverview(days, authentication.getName())));
    }

    @GetMapping("/analytics/locations")
    public ResponseEntity<ApiResponse<LocationAnalyticsResponse>> getLocationAnalytics(
            @RequestParam(defaultValue = "30") int days,
            Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.success(
                adminAnalyticsService.getLocations(days, authentication.getName())));
    }

    @GetMapping("/analytics/endpoints")
    public ResponseEntity<ApiResponse<List<EndpointPerformanceResponse>>> getEndpointPerformance(
            @RequestParam(defaultValue = "7") int days,
            Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.success(
                adminAnalyticsService.getEndpointPerformance(days, authentication.getName())));
    }
}
