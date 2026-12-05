package com.example.backend.match.service.impl;

import com.example.backend.base.BaseService;
import com.example.backend.enums.BracketSlot;
import com.example.backend.enums.BracketType;
import com.example.backend.enums.EventFormat;
import com.example.backend.enums.EventStatus;
import com.example.backend.enums.MatchStatus;
import com.example.backend.enums.MatchType;
import com.example.backend.enums.Role;
import com.example.backend.event.dto.response.PoolStandingResponse;
import com.example.backend.event.entity.Event;
import com.example.backend.event.entity.Pool;
import com.example.backend.event.entity.PoolEntry;
import com.example.backend.event.entity.Team;
import com.example.backend.event.repository.EventRefereeRepository;
import com.example.backend.event.repository.EventRepository;
import com.example.backend.event.repository.PoolRepository;
import com.example.backend.exception.ForbiddenException;
import com.example.backend.exception.NotFoundException;
import com.example.backend.exception.ValidationException;
import com.example.backend.match.dto.request.ForfeitRequest;
import com.example.backend.match.dto.response.MatchResponse;
import com.example.backend.match.dto.ScoreRules;
import com.example.backend.match.dto.request.ScoreUpdateRequest;
import com.example.backend.match.entity.BracketSlotSource;
import com.example.backend.match.entity.Match;
import com.example.backend.match.mapper.MatchMapper;
import com.example.backend.match.repository.BracketSlotSourceRepository;
import com.example.backend.match.repository.MatchRepository;
import com.example.backend.match.service.MatchService;
import com.example.backend.user.entity.User;
import com.example.backend.user.repository.UserRepository;
import com.example.backend.utils.StandingsCalculator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class MatchServiceImpl extends BaseService<Match, UUID, MatchResponse> implements MatchService {

    private final MatchRepository matchRepository;
    private final PoolRepository poolRepository;
    private final EventRepository eventRepository;
    private final BracketSlotSourceRepository bracketSlotSourceRepository;
    private final EventRefereeRepository eventRefereeRepository;
    private final UserRepository userRepository;
    private final MatchMapper matchMapper;

    public MatchServiceImpl(MatchRepository matchRepository, PoolRepository poolRepository,
                             EventRepository eventRepository, BracketSlotSourceRepository bracketSlotSourceRepository,
                             EventRefereeRepository eventRefereeRepository, UserRepository userRepository,
                             MatchMapper matchMapper) {
        super(matchRepository, matchMapper::toResponse, "Match", userRepository);
        this.matchRepository = matchRepository;
        this.poolRepository = poolRepository;
        this.eventRepository = eventRepository;
        this.bracketSlotSourceRepository = bracketSlotSourceRepository;
        this.eventRefereeRepository = eventRefereeRepository;
        this.userRepository = userRepository;
        this.matchMapper = matchMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public MatchResponse getMatchById(UUID eventId, UUID matchId) {
        Match match = findMatchInEvent(eventId, matchId);
        return matchMapper.toResponse(match);
    }

    @Override
    @Transactional
    public MatchResponse updateScore(UUID eventId, UUID matchId, ScoreUpdateRequest request, String username) {
        Match match = findMatchInEvent(eventId, matchId);

        verifyMatchAccess(match, username);
        requireEventNotCompleted(match);

        if (match.getStatus() == MatchStatus.SKIPPED) {
            throw new ValidationException("Cannot score a skipped match");
        }
        if (match.getTeam1() == null || match.getTeam2() == null) {
            throw new ValidationException("Cannot record a score before both teams are set");
        }
        if (request.getTeam1Score() == null || request.getTeam2Score() == null) {
            throw new ValidationException("Both scores are required");
        }
        com.example.backend.validation.ScoreRules.validate(match, request.getTeam1Score(), request.getTeam2Score());

        Team newWinner = request.getTeam1Score() > request.getTeam2Score() ? match.getTeam1() : match.getTeam2();
        boolean wasFinished = match.getStatus().isFinished();
        boolean winnerChanged = match.getWinner() != null && !match.getWinner().getId().equals(newWinner.getId());
        requireEditableMatch(match, winnerChanged);

        match.setTeam1Score(request.getTeam1Score());
        match.setTeam2Score(request.getTeam2Score());
        match.setStatus(MatchStatus.COMPLETED);
        match.setWinner(newWinner);

        matchRepository.saveAndFlush(match);
        advanceTournamentState(match, wasFinished, winnerChanged);

        return matchMapper.toResponse(match);
    }

    @Override
    @Transactional
    public MatchResponse updateRules(UUID eventId, UUID matchId, ScoreRules request, String username) {
        Match match = findMatchInEvent(eventId, matchId);

        verifyMatchAccess(match, username);
        requireEventNotCompleted(match);

        if (match.getStatus().isFinished()) {
            throw new ValidationException("Cannot change scoring rules after a match has a result");
        }

        int nextTarget = request.getTargetScore() != null ? request.getTargetScore() : match.getTargetScore();
        int nextCap = request.getScoreCap() != null ? request.getScoreCap() : match.getScoreCap();
        if (nextTarget < 1) {
            throw new ValidationException("Target score must be at least 1");
        }
        if (nextCap < nextTarget) {
            throw new ValidationException("Score cap must be greater than or equal to target score");
        }

        if (request.getTargetScore() != null) {
            match.setTargetScore(request.getTargetScore());
        }
        if (request.getWinByTwo() != null) {
            match.setWinByTwo(request.getWinByTwo());
        }
        if (request.getScoreCap() != null) {
            match.setScoreCap(request.getScoreCap());
        }

        matchRepository.save(match);
        return matchMapper.toResponse(match);
    }

    @Override
    @Transactional
    public MatchResponse recordForfeit(UUID eventId, UUID matchId, ForfeitRequest request, String username) {
        Match match = findMatchInEvent(eventId, matchId);

        verifyMatchAccess(match, username);
        requireEventNotCompleted(match);

        if (match.getStatus() == MatchStatus.SKIPPED) {
            throw new ValidationException("Cannot record a forfeit on a skipped match");
        }
        if (match.getTeam1() == null || match.getTeam2() == null) {
            throw new ValidationException("Cannot record a forfeit before both teams are set");
        }
        if (request.getStatus() != MatchStatus.FORFEIT && request.getStatus() != MatchStatus.WALKOVER) {
            throw new ValidationException("Status must be forfeit or walkover");
        }

        Team winnerTeam;
        if (request.getWinnerId() != null && request.getWinnerId().equals(match.getTeam1().getId())) {
            winnerTeam = match.getTeam1();
        } else if (request.getWinnerId() != null && request.getWinnerId().equals(match.getTeam2().getId())) {
            winnerTeam = match.getTeam2();
        } else {
            throw new ValidationException("Winner must be one of the two teams in this match");
        }

        boolean wasFinished = match.getStatus().isFinished();
        boolean winnerChanged = match.getWinner() != null && !match.getWinner().getId().equals(winnerTeam.getId());
        requireEditableMatch(match, winnerChanged);

        match.setWinner(winnerTeam);
        match.setStatus(request.getStatus());
        match.setTeam1Score(null);
        match.setTeam2Score(null);

        matchRepository.saveAndFlush(match);
        advanceTournamentState(match, wasFinished, winnerChanged);

        return matchMapper.toResponse(match);
    }

    private Match findMatchInEvent(UUID eventId, UUID matchId) {
        Match match = findByIdOrThrow(matchId);
        if (match.getEvent() == null || !match.getEvent().getId().equals(eventId)) {
            throw new NotFoundException("Match not found in this event");
        }
        return match;
    }

    private void requireEventNotCompleted(Match match) {
        if (match.getEvent() != null && match.getEvent().getStatus() == EventStatus.COMPLETED) {
            throw new ValidationException("Cannot edit matches after an event is completed");
        }
    }

    private void requireEditableMatch(Match match, boolean winnerChanged) {
        if (match.getMatchType() == MatchType.POOL) {
            boolean bracketStarted = matchRepository.findByEventIdAndMatchType(match.getEvent().getId(), MatchType.BRACKET)
                    .stream()
                    .anyMatch(m -> m.getStatus().isFinished());
            if (bracketStarted) {
                throw new ValidationException("Cannot edit pool matches after elimination matches have been played");
            }
        } else if (match.getMatchType() == MatchType.BRACKET && winnerChanged && hasFinishedDownstreamMatch(match)) {
            throw new ValidationException("Cannot change the winner after a subsequent bracket match has been played");
        }
    }

    private boolean hasFinishedDownstreamMatch(Match match) {
        Match winnerNext = match.getWinnerNextMatch();
        if (winnerNext != null && winnerNext.getStatus().isFinished()) {
            return true;
        }
        Match loserNext = match.getLoserNextMatch();
        return loserNext != null && loserNext.getStatus().isFinished();
    }

    private void advanceTournamentState(Match match, boolean wasFinished, boolean winnerChanged) {
        try {
            if (match.getMatchType() == MatchType.POOL) {
                checkAndAdvancePoolWinners(match.getPool());
            } else if (match.getMatchType() == MatchType.BRACKET && (!wasFinished || winnerChanged)) {
                advanceInBracket(match);
            }

            // Check and update event lifecycle status
            updateEventStatus(match.getEvent());
            eventRepository.save(match.getEvent());

        } catch (Exception e) {
            // Log error but don't fail the score update
            System.err.println("Error advancing tournament state: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void verifyMatchAccess(Match match, String username) {
        User actor = userRepository.findByUsername(username)
                .orElseThrow(() -> new ForbiddenException("You do not have permission to update this match"));
        if (actor.getRole() == Role.ADMIN) {
            return;
        }
        var tournament = match.getEvent().getTournament();
        boolean isOrganizerOwner = actor.getRole() == Role.ORGANIZER
                && tournament.getOwner() != null
                && tournament.getOwner().getUsername().equals(username);
        if (isOrganizerOwner) {
            return;
        }
        boolean isAssignedReferee = actor.getRole() == Role.REFEREE && eventRefereeRepository
                .existsByEventIdAndRefereeUsername(match.getEvent().getId(), username);
        if (!isAssignedReferee) {
            throw new ForbiddenException("You do not have permission to update this match");
        }
    }

    private void checkAndAdvancePoolWinners(Pool pool) {
        List<Match> poolMatches = matchRepository.findByPoolId(pool.getId());

        boolean allComplete = poolMatches.stream()
                .allMatch(m -> m.getStatus().isFinished());

        if (!allComplete)
            return;

        pool.setComplete(true);
        poolRepository.save(pool);

        List<Team> teams = teamsInPool(pool);
        List<PoolStandingResponse> standings = StandingsCalculator.compute(teams, poolMatches);

        Event event = pool.getEvent();
        int advancementPerPool = event.getAdvancementPerPool();
        for (int rank = 1; rank <= advancementPerPool && rank <= standings.size(); rank++) {
            seedBracketSlot(pool, rank, resolveTeam(teams, standings.get(rank - 1).getTeamId()));
        }

        if (event.getWildcardCount() > 0
                && poolRepository.findByEventId(event.getId()).stream().allMatch(Pool::isComplete)) {
            resolveWildcardSlots(event);
        }
    }

    // Ranks every pool's non-advancing finishers globally to fill the WILDCARD-typed bracket
    // slots BracketGenerator pre-created. Only called once the last pool completes, since which
    // pools' runners-up qualify isn't knowable until every pool has finished.
    private void resolveWildcardSlots(Event event) {
        record Candidate(Team team, PoolStandingResponse standing) {
        }

        int advancementPerPool = event.getAdvancementPerPool();
        List<Candidate> candidates = new ArrayList<>();
        for (Pool otherPool : poolRepository.findByEventId(event.getId())) {
            List<Team> teams = teamsInPool(otherPool);
            List<PoolStandingResponse> standings = StandingsCalculator.compute(teams, matchRepository.findByPoolId(otherPool.getId()));
            for (int i = advancementPerPool; i < standings.size(); i++) {
                candidates.add(new Candidate(resolveTeam(teams, standings.get(i).getTeamId()), standings.get(i)));
            }
        }

        // ponytail: cross-pool ranking skips head-to-head since pools rarely share opponents -
        // wins, then point differential, then points-for, same as StandingsCalculator's other tiers.
        candidates.sort(Comparator
                .comparingInt((Candidate c) -> -c.standing().getWins())
                .thenComparingInt(c -> -c.standing().getPointDifferential())
                .thenComparingInt(c -> -c.standing().getPointsFor()));

        int wildcardCount = event.getWildcardCount();
        for (int rank = 1; rank <= wildcardCount && rank <= candidates.size(); rank++) {
            seedWildcardSlot(event, rank, candidates.get(rank - 1).team());
        }
    }

    private void seedWildcardSlot(Event event, int wildcardRank, Team seedTeam) {
        List<BracketSlotSource> sources = bracketSlotSourceRepository
                .findByBracketMatch_Event_IdAndWildcardRank(event.getId(), wildcardRank);
        for (BracketSlotSource source : sources) {
            Match match = source.getBracketMatch();
            if (source.getSlot() == BracketSlot.TEAM1) {
                match.setTeam1(seedTeam);
            } else {
                match.setTeam2(seedTeam);
            }
            matchRepository.save(match);
        }
    }

    private List<Team> teamsInPool(Pool pool) {
        return pool.getPoolEntries().stream().map(PoolEntry::getTeam).toList();
    }

    private Team resolveTeam(List<Team> teams, UUID teamId) {
        return teams.stream().filter(t -> t.getId().equals(teamId)).findFirst().orElseThrow();
    }

    private void seedBracketSlot(Pool pool, int sourceRank, Team seedTeam) {
        List<BracketSlotSource> sources = bracketSlotSourceRepository
                .findBySourcePoolIdAndSourceRank(pool.getId(), sourceRank);
        for (BracketSlotSource source : sources) {
            Match match = source.getBracketMatch();
            if (source.getSlot() == BracketSlot.TEAM1) {
                match.setTeam1(seedTeam);
            } else {
                match.setTeam2(seedTeam);
            }
            matchRepository.save(match);
        }
    }

    private void advanceInBracket(Match match) {
        if (match.getWinner() == null)
            return;

        if (match.getBracketType() == BracketType.FINAL && match.getBracketRound() == 1) {
            // Grand-final game 1 has no winnerNextMatch/loserNextMatch - it either decides the
            // event outright (winners' champion sweeps) or forces game 2 (reset).
            resolveGrandFinalGame1(match);
            return;
        }

        route(match.getWinnerNextMatch(), match.getWinnerNextSlot(), match.getWinner(), true);
        route(match.getLoserNextMatch(), match.getLoserNextSlot(), computeLoser(match), false);
    }

    // team1 in the grand final is always the winners'-bracket champion (BracketGenerator wires
    // winnerNextSlot=TEAM1 for the WB final, TEAM2 for the LB final) - if that side also wins
    // game 1, the losers' finalist is eliminated on their 2nd loss and no reset is needed.
    private void resolveGrandFinalGame1(Match game1) {
        Match game2 = matchRepository
                .findByEventIdAndBracketTypeAndBracketRound(game1.getEvent().getId(), BracketType.FINAL, 2)
                .orElseThrow();

        if (game1.getWinner().getId().equals(game1.getTeam1().getId())) {
            game2.setStatus(MatchStatus.SKIPPED);
        } else {
            game2.setTeam1(game1.getTeam1());
            game2.setTeam2(game1.getTeam2());
        }
        matchRepository.save(game2);
    }

    private Team computeLoser(Match match) {
        return match.getTeam1().getId().equals(match.getWinner().getId())
                ? match.getTeam2()
                : match.getTeam1();
    }

    private void route(Match targetMatch, BracketSlot slot, Team team, boolean checkForBye) {
        if (targetMatch == null || slot == null || team == null)
            return;

        if (slot == BracketSlot.TEAM1) {
            targetMatch.setTeam1(team);
        } else {
            targetMatch.setTeam2(team);
        }
        matchRepository.save(targetMatch);

        if (!checkForBye)
            return;

        // Structural bye: only auto-complete when this match has exactly one incoming feeder
        // across winner edges, loser edges (e.g., double-elim drop-ins), and direct pool/wildcard
        // slot sources.
        int incomingFeeders = matchRepository.findByWinnerNextMatch_Id(targetMatch.getId()).size()
                + matchRepository.findByLoserNextMatch_Id(targetMatch.getId()).size()
                + bracketSlotSourceRepository.findByBracketMatch_Id(targetMatch.getId()).size();
        if (incomingFeeders == 1) {
            targetMatch.setTeam1Score(0);
            targetMatch.setTeam2Score(0);
            targetMatch.setWinner(team);
            targetMatch.setStatus(MatchStatus.COMPLETED);
            matchRepository.save(targetMatch);
            advanceInBracket(targetMatch);
        }
    }

    private void updateEventStatus(Event event) {
        // 1. Check for transition from POOL_PLAY to ELIMINATION
        if (event.getStatus() == EventStatus.POOL_PLAY) {
            boolean allPoolsComplete = poolRepository.findByEventId(event.getId()).stream()
                    .allMatch(Pool::isComplete);

            if (allPoolsComplete) {
                event.setStatus(event.getFormat() == EventFormat.ROUND_ROBIN_ONLY
                        ? EventStatus.COMPLETED
                        : EventStatus.ELIMINATION);
            }
        }

        // 2. Check for transition to COMPLETED
        if (event.getStatus() == EventStatus.ELIMINATION) {
            List<Match> eliminationMatches = matchRepository.findByEventId(event.getId()).stream()
                    .filter(m -> m.getMatchType() == MatchType.BRACKET)
                    .toList();

            // Exclude the optional WINNERS 3rd-place match from the completion check: the terminal
            // WINNERS match (nothing to advance to) that is a loser-edge target. Filtering to
            // WINNERS avoids mistaking a 1-match Series A/B consolation (LOSERS) final for an
            // optional 3rd-place match.
            Set<UUID> loserEdgeTargetIds = eliminationMatches.stream()
                    .map(Match::getLoserNextMatch)
                    .filter(m -> m != null)
                    .map(Match::getId)
                    .collect(Collectors.toSet());

            boolean allComplete = eliminationMatches.stream()
                    .filter(m -> !isOptionalThirdPlaceMatch(m, loserEdgeTargetIds))
                    .allMatch(m -> m.getStatus().isFinished());

            if (allComplete && !eliminationMatches.isEmpty()) {
                eliminationMatches.stream()
                        .filter(m -> isOptionalThirdPlaceMatch(m, loserEdgeTargetIds) && !m.getStatus().isFinished())
                        .forEach(thirdPlace -> {
                            thirdPlace.setStatus(MatchStatus.SKIPPED);
                            matchRepository.save(thirdPlace);
                        });
                event.setStatus(EventStatus.COMPLETED);
            }
        }
    }

    private boolean isOptionalThirdPlaceMatch(Match match, Set<UUID> loserEdgeTargetIds) {
        return match.getBracketType() == BracketType.WINNERS
                && match.getWinnerNextMatch() == null
                && loserEdgeTargetIds.contains(match.getId());
    }
}
