package com.example.backend.match.repository;

import com.example.backend.enums.BracketType;
import com.example.backend.enums.MatchStatus;
import com.example.backend.enums.MatchType;
import com.example.backend.match.entity.Match;
import com.example.backend.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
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

    long countByEventId(UUID eventId);

    long countByEventIdAndStatusNot(UUID eventId, MatchStatus status);

    long countByEventIdAndStatusIn(UUID eventId, Collection<MatchStatus> statuses);

    long countByStatusNot(MatchStatus status);

    long countByStatusIn(Collection<MatchStatus> statuses);

    long countByEventTournamentOwner(User owner);

    long countByEventTournamentOwnerAndStatusNot(User owner, MatchStatus status);

    long countByEventTournamentOwnerAndStatusIn(User owner, Collection<MatchStatus> statuses);
}
