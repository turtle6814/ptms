package com.example.backend.event.controller;

import com.example.backend.dto.ApiResponse;
import com.example.backend.dto.PageResponse;
import com.example.backend.enums.EventStatus;
import com.example.backend.event.dto.request.AssignRefereeRequest;
import com.example.backend.event.dto.request.UpdateEventRequest;
import com.example.backend.event.dto.response.EventRefereeResponse;
import com.example.backend.event.dto.response.EventResponse;
import com.example.backend.event.dto.response.EventSummaryResponse;
import com.example.backend.event.service.EventService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/events")
@RequiredArgsConstructor
public class EventController {

    private final EventService eventService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<EventSummaryResponse>>> getEvents(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) EventStatus status,
            @RequestParam(required = false) UUID tournamentId,
            Authentication authentication) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);
        PageRequest pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(ApiResponse.success(
                eventService.getEvents(status, tournamentId, pageable, authentication.getName())));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<EventResponse>> getEventById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(eventService.getEventById(id)));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<EventResponse>> updateEvent(@PathVariable UUID id,
            @Valid @RequestBody UpdateEventRequest request, Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.success(eventService.updateEvent(id, request, authentication.getName())));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteEvent(@PathVariable UUID id, Authentication authentication) {
        eventService.deleteEvent(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/referees")
    public ResponseEntity<ApiResponse<List<EventRefereeResponse>>> getReferees(@PathVariable UUID id,
            Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.success(eventService.getReferees(id, authentication.getName())));
    }

    @PostMapping("/{id}/referees")
    public ResponseEntity<ApiResponse<EventRefereeResponse>> assignReferee(@PathVariable UUID id,
            @Valid @RequestBody AssignRefereeRequest request, Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                eventService.assignReferee(id, request.getUserId(), authentication.getName())));
    }

    @DeleteMapping("/{id}/referees/{userId}")
    public ResponseEntity<Void> unassignReferee(@PathVariable UUID id, @PathVariable UUID userId,
            Authentication authentication) {
        eventService.unassignReferee(id, userId, authentication.getName());
        return ResponseEntity.noContent().build();
    }
}
