package com.example.backend.referee.controller;

import com.example.backend.dto.ApiResponse;
import com.example.backend.event.dto.response.EventSummaryResponse;
import com.example.backend.event.service.EventService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/referee")
@RequiredArgsConstructor
public class RefereeController {

    private final EventService eventService;

    @GetMapping("/events")
    public ResponseEntity<ApiResponse<List<EventSummaryResponse>>> getAssignedEvents(Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.success(eventService.getAssignedEvents(authentication.getName())));
    }
}
