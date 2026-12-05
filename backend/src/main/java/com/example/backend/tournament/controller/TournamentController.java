package com.example.backend.tournament.controller;

import com.example.backend.dto.ApiResponse;
import com.example.backend.dto.PageResponse;
import com.example.backend.event.dto.request.CreateEventRequest;
import com.example.backend.event.dto.response.EventResponse;
import com.example.backend.event.dto.response.EventSummaryResponse;
import com.example.backend.event.service.EventService;
import com.example.backend.tournament.dto.request.CreateTournamentRequest;
import com.example.backend.tournament.dto.request.UpdateTournamentRequest;
import com.example.backend.tournament.dto.response.TournamentResponse;
import com.example.backend.tournament.service.TournamentService;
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
@RequestMapping("/api/v1/tournaments")
@RequiredArgsConstructor
public class TournamentController {

    private final TournamentService tournamentService;
    private final EventService eventService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<TournamentResponse>>> getTournaments(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search,
            Authentication authentication) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);
        PageRequest pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(ApiResponse.success(
                tournamentService.getTournaments(search, pageable, authentication.getName())));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<TournamentResponse>> createTournament(
            @Valid @RequestBody CreateTournamentRequest request,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(tournamentService.createTournament(request, authentication.getName())));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<TournamentResponse>> getTournamentById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(tournamentService.getTournamentById(id)));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<TournamentResponse>> updateTournament(@PathVariable UUID id,
            @Valid @RequestBody UpdateTournamentRequest request, Authentication authentication) {
        return ResponseEntity
                .ok(ApiResponse.success(tournamentService.updateTournament(id, request, authentication.getName())));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTournament(@PathVariable UUID id, Authentication authentication) {
        tournamentService.deleteTournament(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/events")
    public ResponseEntity<ApiResponse<List<EventSummaryResponse>>> getEvents(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(tournamentService.getEvents(id)));
    }

    @PostMapping("/{id}/events")
    public ResponseEntity<ApiResponse<EventResponse>> createEvent(@PathVariable UUID id,
            @Valid @RequestBody CreateEventRequest request, Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(eventService.createEvent(id, request, authentication.getName())));
    }
}
