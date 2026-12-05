package com.example.backend.organizer.controller;

import com.example.backend.dto.ApiResponse;
import com.example.backend.organizer.dto.response.OrganizerDashboardResponse;
import com.example.backend.organizer.service.OrganizerService;
import com.example.backend.user.dto.response.UserResponse;
import com.example.backend.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/organizer")
@RequiredArgsConstructor
public class OrganizerController {

    private final OrganizerService organizerService;
    private final UserService userService;

    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<OrganizerDashboardResponse>> getDashboard(Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.success(organizerService.getDashboard(authentication.getName())));
    }

    @GetMapping("/referees")
    public ResponseEntity<ApiResponse<List<UserResponse>>> getReferees(Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.success(userService.getReferees(authentication.getName())));
    }
}
