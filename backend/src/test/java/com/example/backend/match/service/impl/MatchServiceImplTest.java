package com.example.backend.match.service.impl;

import com.example.backend.enums.BracketSlot;
import com.example.backend.enums.BracketType;
import com.example.backend.enums.EventStatus;
import com.example.backend.enums.MatchStatus;
import com.example.backend.enums.MatchType;
import com.example.backend.enums.Role;
import com.example.backend.event.entity.Event;
import com.example.backend.event.entity.Pool;
import com.example.backend.event.entity.Team;
import com.example.backend.event.repository.EventRefereeRepository;
import com.example.backend.event.repository.EventRepository;
import com.example.backend.event.repository.PoolRepository;
import com.example.backend.exception.ForbiddenException;
import com.example.backend.exception.NotFoundException;
import com.example.backend.exception.ValidationException;
import com.example.backend.match.dto.ScoreRules;
import com.example.backend.match.dto.request.ForfeitRequest;
import com.example.backend.match.dto.request.ScoreUpdateRequest;
import com.example.backend.match.entity.Match;
import com.example.backend.match.mapper.MatchMapper;
import com.example.backend.match.repository.BracketSlotSourceRepository;
import com.example.backend.match.repository.MatchRepository;
import com.example.backend.tournament.entity.Tournament;
import com.example.backend.user.entity.User;
import com.example.backend.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MatchServiceImplTest {

    private final MatchRepository matchRepository = mock(MatchRepository.class);
    private final PoolRepository poolRepository = mock(PoolRepository.class);
    private final EventRepository eventRepository = mock(EventRepository.class);
    private final BracketSlotSourceRepository bracketSlotSourceRepository = mock(BracketSlotSourceRepository.class);
    private final EventRefereeRepository eventRefereeRepository = mock(EventRefereeRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final MatchMapper matchMapper = mock(MatchMapper.class);

    private final MatchServiceImpl service = new MatchServiceImpl(matchRepository, poolRepository, eventRepository,
            bracketSlotSourceRepository, eventRefereeRepository, userRepository, matchMapper);

    private User owner;
    private Event event;
    private Match match;

    @BeforeEach
    void setUp() {
        owner = User.builder().username("alice").role(Role.ORGANIZER).build();
        Tournament tournament = Tournament.builder().owner(owner).build();
        event = new Event();
        event.setId(UUID.randomUUID());
        event.setTournament(tournament);
        match = Match.builder()
                .id(UUID.randomUUID())
                .event(event)
                .targetScore(11)
                .winByTwo(true)
                .scoreCap(15)
                .status(MatchStatus.PENDING)
                .build();
        when(matchRepository.findById(match.getId())).thenReturn(Optional.of(match));
    }

    @Test
    void updateRulesAllowedForOwner() {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));
        assertDoesNotThrow(() -> service.updateRules(event.getId(), match.getId(), new ScoreRules(), "alice"));
    }

    @Test
    void updateRulesAllowedForAdmin() {
        User admin = User.builder().username("root").role(Role.ADMIN).build();
        when(userRepository.findByUsername("root")).thenReturn(Optional.of(admin));
        assertDoesNotThrow(() -> service.updateRules(event.getId(), match.getId(), new ScoreRules(), "root"));
    }

    @Test
    void updateRulesAllowedForAssignedReferee() {
        User referee = User.builder().username("ref").role(Role.REFEREE).build();
        when(userRepository.findByUsername("ref")).thenReturn(Optional.of(referee));
        when(eventRefereeRepository.existsByEventIdAndRefereeUsername(event.getId(), "ref")).thenReturn(true);

        assertDoesNotThrow(() -> service.updateRules(event.getId(), match.getId(), new ScoreRules(), "ref"));
    }

    @Test
    void updateRulesForbiddenForDemotedReferee() {
        User demoted = User.builder().username("ref").role(Role.USER).build();
        when(userRepository.findByUsername("ref")).thenReturn(Optional.of(demoted));
        when(eventRefereeRepository.existsByEventIdAndRefereeUsername(event.getId(), "ref")).thenReturn(true);

        assertThrows(ForbiddenException.class,
                () -> service.updateRules(event.getId(), match.getId(), new ScoreRules(), "ref"));
    }

    @Test
    void matchMutationsForbiddenForDemotedOrganizerOwner() {
        User demotedOwner = User.builder().username("alice").role(Role.USER).build();
        match.setTeam1(Team.builder().id(UUID.randomUUID()).name("A").event(event).build());
        match.setTeam2(Team.builder().id(UUID.randomUUID()).name("B").event(event).build());
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(demotedOwner));

        ScoreUpdateRequest scoreReq = new ScoreUpdateRequest();
        scoreReq.setTeam1Score(11);
        scoreReq.setTeam2Score(9);
        assertThrows(ForbiddenException.class,
                () -> service.updateScore(event.getId(), match.getId(), scoreReq, "alice"));
        assertThrows(ForbiddenException.class,
                () -> service.updateRules(event.getId(), match.getId(), new ScoreRules(), "alice"));

        ForfeitRequest forfeitReq = new ForfeitRequest();
        forfeitReq.setWinnerId(match.getTeam1().getId());
        forfeitReq.setStatus(MatchStatus.FORFEIT);
        assertThrows(ForbiddenException.class,
                () -> service.recordForfeit(event.getId(), match.getId(), forfeitReq, "alice"));
    }

    @Test
    void updateRulesForbiddenForUnrelatedUser() {
        User stranger = User.builder().username("mallory").role(Role.ORGANIZER).build();
        when(userRepository.findByUsername("mallory")).thenReturn(Optional.of(stranger));
        when(eventRefereeRepository.existsByEventIdAndRefereeUsername(event.getId(), "mallory")).thenReturn(false);

        assertThrows(ForbiddenException.class,
                () -> service.updateRules(event.getId(), match.getId(), new ScoreRules(), "mallory"));
    }

    @Test
    void rejectsMismatchedEventIdOnMatchLookupAndMutation() {
        UUID otherEventId = UUID.randomUUID();
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));

        assertThrows(NotFoundException.class, () -> service.getMatchById(otherEventId, match.getId()));
        assertThrows(NotFoundException.class,
                () -> service.updateRules(otherEventId, match.getId(), new ScoreRules(), "alice"));
    }

    @Test
    void updateRulesRejectsScoreCapBelowTarget() {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));
        ScoreRules invalid = new ScoreRules();
        invalid.setTargetScore(21);
        invalid.setScoreCap(15);

        assertThrows(ValidationException.class,
                () -> service.updateRules(event.getId(), match.getId(), invalid, "alice"));
    }

    @Test
    void updateScoreRejectsUnpopulatedOrSkippedMatch() {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));
        ScoreUpdateRequest req = new ScoreUpdateRequest();
        req.setTeam1Score(11);
        req.setTeam2Score(9);

        assertThrows(ValidationException.class,
                () -> service.updateScore(event.getId(), match.getId(), req, "alice"));

        match.setStatus(MatchStatus.SKIPPED);
        assertThrows(ValidationException.class,
                () -> service.updateScore(event.getId(), match.getId(), req, "alice"));
    }

    @Test
    void completedEventRejectsScoreRulesAndForfeitEdits() {
        event.setStatus(EventStatus.COMPLETED);
        match.setTeam1(Team.builder().id(UUID.randomUUID()).name("A").event(event).build());
        match.setTeam2(Team.builder().id(UUID.randomUUID()).name("B").event(event).build());
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));

        ScoreUpdateRequest scoreReq = new ScoreUpdateRequest();
        scoreReq.setTeam1Score(11);
        scoreReq.setTeam2Score(9);
        assertThrows(ValidationException.class,
                () -> service.updateScore(event.getId(), match.getId(), scoreReq, "alice"));

        assertThrows(ValidationException.class,
                () -> service.updateRules(event.getId(), match.getId(), new ScoreRules(), "alice"));

        ForfeitRequest forfeitReq = new ForfeitRequest();
        forfeitReq.setWinnerId(match.getTeam1().getId());
        forfeitReq.setStatus(MatchStatus.FORFEIT);
        assertThrows(ValidationException.class,
                () -> service.recordForfeit(event.getId(), match.getId(), forfeitReq, "alice"));
    }

    @Test
    void doubleElimDropInMatchDoesNotAutoCompleteAsStructuralBye() {
        event.setStatus(EventStatus.ELIMINATION);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));

        Team lbWinner = Team.builder().id(UUID.randomUUID()).name("A4").event(event).build();
        Team lbLoser = Team.builder().id(UUID.randomUUID()).name("A3").event(event).build();

        Match grandFinal1 = Match.builder()
                .id(UUID.randomUUID())
                .event(event)
                .matchType(MatchType.BRACKET)
                .bracketType(BracketType.FINAL)
                .bracketRound(1)
                .status(MatchStatus.PENDING)
                .build();
        Match lbDropIn = Match.builder()
                .id(UUID.randomUUID())
                .event(event)
                .matchType(MatchType.BRACKET)
                .bracketType(BracketType.LOSERS)
                .bracketRound(2)
                .status(MatchStatus.PENDING)
                .winnerNextMatch(grandFinal1)
                .winnerNextSlot(BracketSlot.TEAM2)
                .build();
        Match wbFinal = Match.builder()
                .id(UUID.randomUUID())
                .event(event)
                .matchType(MatchType.BRACKET)
                .bracketType(BracketType.WINNERS)
                .bracketRound(2)
                .status(MatchStatus.PENDING)
                .loserNextMatch(lbDropIn)
                .loserNextSlot(BracketSlot.TEAM2)
                .build();
        Match lbRound1 = Match.builder()
                .id(UUID.randomUUID())
                .event(event)
                .matchType(MatchType.BRACKET)
                .bracketType(BracketType.LOSERS)
                .bracketRound(1)
                .team1(lbWinner)
                .team2(lbLoser)
                .targetScore(15)
                .winByTwo(true)
                .scoreCap(21)
                .status(MatchStatus.PENDING)
                .winnerNextMatch(lbDropIn)
                .winnerNextSlot(BracketSlot.TEAM1)
                .build();

        when(matchRepository.findById(lbRound1.getId())).thenReturn(Optional.of(lbRound1));
        when(matchRepository.findByWinnerNextMatch_Id(lbDropIn.getId())).thenReturn(List.of(lbRound1));
        when(matchRepository.findByLoserNextMatch_Id(lbDropIn.getId())).thenReturn(List.of(wbFinal));
        when(bracketSlotSourceRepository.findByBracketMatch_Id(lbDropIn.getId())).thenReturn(Collections.emptyList());
        when(matchRepository.findByEventId(event.getId())).thenReturn(List.of(lbRound1, wbFinal, lbDropIn, grandFinal1));

        ScoreUpdateRequest request = new ScoreUpdateRequest();
        request.setTeam1Score(15);
        request.setTeam2Score(10);

        service.updateScore(event.getId(), lbRound1.getId(), request, "alice");

        assertEquals(lbWinner, lbDropIn.getTeam1());
        assertEquals(MatchStatus.PENDING, lbDropIn.getStatus());
        assertNull(lbDropIn.getWinner());
        assertNull(grandFinal1.getTeam2());
    }

    @Test
    void singleElimStructuralByeStillAutoCompletesAndAdvances() {
        event.setStatus(EventStatus.ELIMINATION);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));

        Team teamA = Team.builder().id(UUID.randomUUID()).name("A1").event(event).build();
        Team teamB = Team.builder().id(UUID.randomUUID()).name("B2").event(event).build();

        Match finals = Match.builder()
                .id(UUID.randomUUID())
                .event(event)
                .matchType(MatchType.BRACKET)
                .bracketType(BracketType.WINNERS)
                .bracketRound(3)
                .status(MatchStatus.PENDING)
                .build();
        Match otherSemi = Match.builder()
                .id(UUID.randomUUID())
                .event(event)
                .matchType(MatchType.BRACKET)
                .bracketType(BracketType.WINNERS)
                .bracketRound(2)
                .status(MatchStatus.PENDING)
                .winnerNextMatch(finals)
                .winnerNextSlot(BracketSlot.TEAM1)
                .build();
        Match byeSemi = Match.builder()
                .id(UUID.randomUUID())
                .event(event)
                .matchType(MatchType.BRACKET)
                .bracketType(BracketType.WINNERS)
                .bracketRound(2)
                .status(MatchStatus.PENDING)
                .winnerNextMatch(finals)
                .winnerNextSlot(BracketSlot.TEAM2)
                .build();
        Match round1Match = Match.builder()
                .id(UUID.randomUUID())
                .event(event)
                .matchType(MatchType.BRACKET)
                .bracketType(BracketType.WINNERS)
                .bracketRound(1)
                .team1(teamA)
                .team2(teamB)
                .targetScore(15)
                .winByTwo(true)
                .scoreCap(21)
                .status(MatchStatus.PENDING)
                .winnerNextMatch(byeSemi)
                .winnerNextSlot(BracketSlot.TEAM1)
                .build();

        when(matchRepository.findById(round1Match.getId())).thenReturn(Optional.of(round1Match));
        when(matchRepository.findByWinnerNextMatch_Id(byeSemi.getId())).thenReturn(List.of(round1Match));
        when(matchRepository.findByLoserNextMatch_Id(byeSemi.getId())).thenReturn(Collections.emptyList());
        when(bracketSlotSourceRepository.findByBracketMatch_Id(byeSemi.getId())).thenReturn(Collections.emptyList());
        when(matchRepository.findByWinnerNextMatch_Id(finals.getId())).thenReturn(List.of(otherSemi, byeSemi));
        when(matchRepository.findByLoserNextMatch_Id(finals.getId())).thenReturn(Collections.emptyList());
        when(bracketSlotSourceRepository.findByBracketMatch_Id(finals.getId())).thenReturn(Collections.emptyList());
        when(matchRepository.findByEventId(event.getId())).thenReturn(List.of(round1Match, byeSemi, otherSemi, finals));

        ScoreUpdateRequest request = new ScoreUpdateRequest();
        request.setTeam1Score(15);
        request.setTeam2Score(8);

        service.updateScore(event.getId(), round1Match.getId(), request, "alice");

        assertEquals(MatchStatus.COMPLETED, byeSemi.getStatus());
        assertEquals(teamA, byeSemi.getWinner());
        assertEquals(teamA, finals.getTeam2());
        assertEquals(MatchStatus.PENDING, finals.getStatus());
    }

    @Test
    void completingFinalsSkipsUnplayedThirdPlaceMatch() {
        event.setStatus(EventStatus.ELIMINATION);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));

        Team teamA = Team.builder().id(UUID.randomUUID()).name("A1").event(event).build();
        Team teamB = Team.builder().id(UUID.randomUUID()).name("B1").event(event).build();
        Team teamC = Team.builder().id(UUID.randomUUID()).name("A2").event(event).build();
        Team teamD = Team.builder().id(UUID.randomUUID()).name("B2").event(event).build();

        Match thirdPlace = Match.builder()
                .id(UUID.randomUUID())
                .event(event)
                .matchType(MatchType.BRACKET)
                .bracketType(BracketType.WINNERS)
                .bracketRound(2)
                .bracketPosition(2)
                .team1(teamC)
                .team2(teamD)
                .status(MatchStatus.PENDING)
                .build();
        Match finals = Match.builder()
                .id(UUID.randomUUID())
                .event(event)
                .matchType(MatchType.BRACKET)
                .bracketType(BracketType.WINNERS)
                .bracketRound(2)
                .bracketPosition(1)
                .team1(teamA)
                .team2(teamB)
                .targetScore(15)
                .winByTwo(true)
                .scoreCap(21)
                .status(MatchStatus.PENDING)
                .build();
        Match semi1 = Match.builder()
                .id(UUID.randomUUID())
                .event(event)
                .matchType(MatchType.BRACKET)
                .bracketType(BracketType.WINNERS)
                .bracketRound(1)
                .bracketPosition(1)
                .status(MatchStatus.COMPLETED)
                .winnerNextMatch(finals)
                .winnerNextSlot(BracketSlot.TEAM1)
                .loserNextMatch(thirdPlace)
                .loserNextSlot(BracketSlot.TEAM1)
                .build();
        Match semi2 = Match.builder()
                .id(UUID.randomUUID())
                .event(event)
                .matchType(MatchType.BRACKET)
                .bracketType(BracketType.WINNERS)
                .bracketRound(1)
                .bracketPosition(2)
                .status(MatchStatus.COMPLETED)
                .winnerNextMatch(finals)
                .winnerNextSlot(BracketSlot.TEAM2)
                .loserNextMatch(thirdPlace)
                .loserNextSlot(BracketSlot.TEAM2)
                .build();

        when(matchRepository.findById(finals.getId())).thenReturn(Optional.of(finals));
        when(matchRepository.findByEventId(event.getId())).thenReturn(List.of(semi1, semi2, finals, thirdPlace));

        ScoreUpdateRequest request = new ScoreUpdateRequest();
        request.setTeam1Score(15);
        request.setTeam2Score(10);

        service.updateScore(event.getId(), finals.getId(), request, "alice");

        assertEquals(EventStatus.COMPLETED, event.getStatus());
        assertEquals(MatchStatus.SKIPPED, thirdPlace.getStatus());
    }

    @Test
    void savedPoolMatchCanBeReEditedUntilEliminationStarts() {
        event.setStatus(EventStatus.POOL_PLAY);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));

        Team teamA = Team.builder().id(UUID.randomUUID()).name("A1").event(event).build();
        Team teamB = Team.builder().id(UUID.randomUUID()).name("A2").event(event).build();
        Pool pool = new Pool();
        pool.setId(UUID.randomUUID());
        pool.setEvent(event);

        Match poolMatch = Match.builder()
                .id(UUID.randomUUID())
                .event(event)
                .pool(pool)
                .matchType(MatchType.POOL)
                .team1(teamA)
                .team2(teamB)
                .winner(teamA)
                .targetScore(11)
                .winByTwo(true)
                .scoreCap(15)
                .status(MatchStatus.WALKOVER)
                .build();
        Match pendingSemi = Match.builder()
                .id(UUID.randomUUID())
                .event(event)
                .matchType(MatchType.BRACKET)
                .bracketType(BracketType.WINNERS)
                .status(MatchStatus.PENDING)
                .build();

        when(matchRepository.findById(poolMatch.getId())).thenReturn(Optional.of(poolMatch));
        when(matchRepository.findByEventIdAndMatchType(event.getId(), MatchType.BRACKET))
                .thenReturn(List.of(pendingSemi));
        when(matchRepository.findByPoolId(pool.getId())).thenReturn(List.of(poolMatch, Match.builder()
                .id(UUID.randomUUID()).event(event).pool(pool).status(MatchStatus.PENDING).build()));

        // Convert saved WALKOVER into a scored COMPLETED match
        ScoreUpdateRequest scoreReq = new ScoreUpdateRequest();
        scoreReq.setTeam1Score(6);
        scoreReq.setTeam2Score(11);
        service.updateScore(event.getId(), poolMatch.getId(), scoreReq, "alice");
        assertEquals(MatchStatus.COMPLETED, poolMatch.getStatus());
        assertEquals(teamB, poolMatch.getWinner());
        assertEquals(6, poolMatch.getTeam1Score());
        assertEquals(11, poolMatch.getTeam2Score());

        // Convert saved COMPLETED match back to FORFEIT
        ForfeitRequest forfeitReq = new ForfeitRequest();
        forfeitReq.setWinnerId(teamA.getId());
        forfeitReq.setStatus(MatchStatus.FORFEIT);
        service.recordForfeit(event.getId(), poolMatch.getId(), forfeitReq, "alice");
        assertEquals(MatchStatus.FORFEIT, poolMatch.getStatus());
        assertEquals(teamA, poolMatch.getWinner());
        assertNull(poolMatch.getTeam1Score());

        // Once a bracket match has been played, editing pool matches is rejected
        pendingSemi.setStatus(MatchStatus.COMPLETED);
        assertThrows(ValidationException.class,
                () -> service.updateScore(event.getId(), poolMatch.getId(), scoreReq, "alice"));
        assertThrows(ValidationException.class,
                () -> service.recordForfeit(event.getId(), poolMatch.getId(), forfeitReq, "alice"));
    }

    @Test
    void savedBracketMatchReEditGuardsPlayedDownstreamMatches() {
        event.setStatus(EventStatus.ELIMINATION);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));

        Team teamA = Team.builder().id(UUID.randomUUID()).name("A1").event(event).build();
        Team teamB = Team.builder().id(UUID.randomUUID()).name("B2").event(event).build();

        Match finals = Match.builder()
                .id(UUID.randomUUID())
                .event(event)
                .matchType(MatchType.BRACKET)
                .bracketType(BracketType.WINNERS)
                .bracketRound(2)
                .bracketPosition(1)
                .team1(teamA)
                .status(MatchStatus.PENDING)
                .build();
        Match thirdPlace = Match.builder()
                .id(UUID.randomUUID())
                .event(event)
                .matchType(MatchType.BRACKET)
                .bracketType(BracketType.WINNERS)
                .bracketRound(2)
                .bracketPosition(2)
                .team1(teamB)
                .status(MatchStatus.PENDING)
                .build();
        Match semi1 = Match.builder()
                .id(UUID.randomUUID())
                .event(event)
                .matchType(MatchType.BRACKET)
                .bracketType(BracketType.WINNERS)
                .bracketRound(1)
                .bracketPosition(1)
                .team1(teamA)
                .team2(teamB)
                .team1Score(15)
                .team2Score(10)
                .winner(teamA)
                .targetScore(15)
                .winByTwo(true)
                .scoreCap(21)
                .status(MatchStatus.COMPLETED)
                .winnerNextMatch(finals)
                .winnerNextSlot(BracketSlot.TEAM1)
                .loserNextMatch(thirdPlace)
                .loserNextSlot(BracketSlot.TEAM1)
                .build();

        when(matchRepository.findById(semi1.getId())).thenReturn(Optional.of(semi1));
        when(matchRepository.findByEventId(event.getId())).thenReturn(List.of(semi1, finals, thirdPlace));
        when(matchRepository.findByWinnerNextMatch_Id(finals.getId())).thenReturn(List.of(semi1, Match.builder().build()));
        when(matchRepository.findByLoserNextMatch_Id(finals.getId())).thenReturn(Collections.emptyList());
        when(bracketSlotSourceRepository.findByBracketMatch_Id(finals.getId())).thenReturn(Collections.emptyList());

        // Before downstream matches are played, reversing the semifinal winner re-routes finals and 3rd-place
        ScoreUpdateRequest flipWinner = new ScoreUpdateRequest();
        flipWinner.setTeam1Score(10);
        flipWinner.setTeam2Score(15);
        service.updateScore(event.getId(), semi1.getId(), flipWinner, "alice");
        assertEquals(teamB, semi1.getWinner());
        assertEquals(teamB, finals.getTeam1());
        assertEquals(teamA, thirdPlace.getTeam1());

        // Once 3rd-place has been played, fixing score while keeping the same winner is still allowed
        thirdPlace.setStatus(MatchStatus.COMPLETED);
        ScoreUpdateRequest sameWinnerScoreFix = new ScoreUpdateRequest();
        sameWinnerScoreFix.setTeam1Score(12);
        sameWinnerScoreFix.setTeam2Score(15);
        service.updateScore(event.getId(), semi1.getId(), sameWinnerScoreFix, "alice");
        assertEquals(12, semi1.getTeam1Score());
        assertEquals(teamB, semi1.getWinner());

        // Changing the winner after a downstream match was played is rejected
        ScoreUpdateRequest reverseAfterDownstream = new ScoreUpdateRequest();
        reverseAfterDownstream.setTeam1Score(15);
        reverseAfterDownstream.setTeam2Score(12);
        assertThrows(ValidationException.class,
                () -> service.updateScore(event.getId(), semi1.getId(), reverseAfterDownstream, "alice"));
    }
}
