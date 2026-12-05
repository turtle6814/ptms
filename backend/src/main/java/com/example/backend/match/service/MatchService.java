package com.example.backend.match.service;

import com.example.backend.match.dto.ScoreRules;
import com.example.backend.match.dto.request.ForfeitRequest;
import com.example.backend.match.dto.request.ScoreUpdateRequest;
import com.example.backend.match.dto.response.MatchResponse;

import java.util.UUID;

public interface MatchService {
    MatchResponse getMatchById(UUID eventId, UUID matchId);

    MatchResponse updateScore(UUID eventId, UUID matchId, ScoreUpdateRequest request, String username);

    MatchResponse updateRules(UUID eventId, UUID matchId, ScoreRules request, String username);

    MatchResponse recordForfeit(UUID eventId, UUID matchId, ForfeitRequest request, String username);
}
