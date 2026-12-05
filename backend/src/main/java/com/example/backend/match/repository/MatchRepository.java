package com.example.backend.match.repository;

import com.example.backend.enums.BracketType;
import com.example.backend.enums.MatchType;
import com.example.backend.match.entity.Match;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MatchRepository extends JpaRepository<Match, UUID> {
    List<Match> findByEventId(UUID eventId);

    List<Match> findByPoolId(UUID poolId);

    List<Match> findByEventIdAndMatchType(UUID eventId, MatchType matchType);

    List<Match> findByWinnerNextMatch_Id(UUID matchId);

    List<Match> findByLoserNextMatch_Id(UUID matchId);

    Optional<Match> findByEventIdAndBracketTypeAndBracketRound(UUID eventId, BracketType bracketType,
            Integer bracketRound);
}
