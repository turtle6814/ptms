package com.example.backend.tournament.service;

import com.example.backend.dto.PageResponse;
import com.example.backend.event.dto.response.EventSummaryResponse;
import com.example.backend.tournament.dto.request.CreateTournamentRequest;
import com.example.backend.tournament.dto.request.UpdateTournamentRequest;
import com.example.backend.tournament.dto.response.TournamentResponse;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface TournamentService {
    PageResponse<TournamentResponse> getTournaments(String search, Pageable pageable, String username);

    TournamentResponse getTournamentById(UUID id);

    TournamentResponse createTournament(CreateTournamentRequest request, String username);

    TournamentResponse updateTournament(UUID id, UpdateTournamentRequest request, String username);

    void deleteTournament(UUID id, String username);

    List<EventSummaryResponse> getEvents(UUID tournamentId);
}
