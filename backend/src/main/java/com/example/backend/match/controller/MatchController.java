package com.example.backend.match.controller;

import com.example.backend.dto.ApiResponse;
import com.example.backend.event.dto.response.EventResponse;
import com.example.backend.event.service.EventService;
import com.example.backend.match.dto.ScoreRules;
import com.example.backend.match.dto.request.ForfeitRequest;
import com.example.backend.match.dto.request.ScoreUpdateRequest;
import com.example.backend.match.dto.response.MatchResponse;
import com.example.backend.match.service.MatchService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/events/{eventId}/matches")
@RequiredArgsConstructor
public class MatchController {

    private final MatchService matchService;
    private final EventService eventService;
    private final SimpMessagingTemplate messagingTemplate;

    @GetMapping("/{matchId}")
    public ResponseEntity<ApiResponse<MatchResponse>> getMatchById(
            @PathVariable UUID eventId,
            @PathVariable UUID matchId) {
        return ResponseEntity.ok(ApiResponse.success(matchService.getMatchById(eventId, matchId)));
    }

    @PutMapping("/{matchId}/score")
    public ResponseEntity<ApiResponse<EventResponse>> updateScore(
            @PathVariable UUID eventId,
            @PathVariable UUID matchId,
            @Valid @RequestBody ScoreUpdateRequest request,
            Authentication authentication) {

        matchService.updateScore(eventId, matchId, request, authentication.getName());
        EventResponse fullEvent = eventService.getEventById(eventId);
        messagingTemplate.convertAndSend("/topic/event/" + eventId, fullEvent);

        return ResponseEntity.ok(ApiResponse.success(fullEvent));
    }

    @PatchMapping("/{matchId}/rules")
    public ResponseEntity<ApiResponse<EventResponse>> updateRules(
            @PathVariable UUID eventId,
            @PathVariable UUID matchId,
            @Valid @RequestBody ScoreRules request,
            Authentication authentication) {

        matchService.updateRules(eventId, matchId, request, authentication.getName());
        EventResponse fullEvent = eventService.getEventById(eventId);
        messagingTemplate.convertAndSend("/topic/event/" + eventId, fullEvent);

        return ResponseEntity.ok(ApiResponse.success(fullEvent));
    }

    @PutMapping("/{matchId}/forfeit")
    public ResponseEntity<ApiResponse<EventResponse>> recordForfeit(
            @PathVariable UUID eventId,
            @PathVariable UUID matchId,
            @Valid @RequestBody ForfeitRequest request,
            Authentication authentication) {

        matchService.recordForfeit(eventId, matchId, request, authentication.getName());
        EventResponse fullEvent = eventService.getEventById(eventId);
        messagingTemplate.convertAndSend("/topic/event/" + eventId, fullEvent);

        return ResponseEntity.ok(ApiResponse.success(fullEvent));
    }
}
