package com.example.backend.organizer.service.impl;

import com.example.backend.enums.EventStatus;
import com.example.backend.enums.MatchStatus;
import com.example.backend.enums.Role;
import com.example.backend.event.dto.response.EventSummaryResponse;
import com.example.backend.event.mapper.EventMapper;
import com.example.backend.event.repository.EventRefereeRepository;
import com.example.backend.event.repository.EventRepository;
import com.example.backend.event.repository.TeamRepository;
import com.example.backend.exception.ForbiddenException;
import com.example.backend.exception.NotFoundException;
import com.example.backend.match.repository.MatchRepository;
import com.example.backend.organizer.dto.response.OrganizerDashboardResponse;
import com.example.backend.organizer.service.OrganizerService;
import com.example.backend.tournament.entity.Tournament;
import com.example.backend.tournament.mapper.TournamentMapper;
import com.example.backend.tournament.repository.TournamentRepository;
import com.example.backend.user.entity.User;
import com.example.backend.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class OrganizerServiceImpl implements OrganizerService {

    private static final Set<MatchStatus> PLAYED_STATUSES = Set.of(
            MatchStatus.COMPLETED, MatchStatus.FORFEIT, MatchStatus.WALKOVER);

    private final UserRepository userRepository;
    private final TournamentRepository tournamentRepository;
    private final EventRepository eventRepository;
    private final TeamRepository teamRepository;
    private final MatchRepository matchRepository;
    private final EventRefereeRepository eventRefereeRepository;
    private final TournamentMapper tournamentMapper;
    private final EventMapper eventMapper;

    @Override
    @Transactional(readOnly = true)
    public OrganizerDashboardResponse getDashboard(String actingUsername) {
        User actor = userRepository.findByUsername(actingUsername)
                .orElseThrow(() -> new NotFoundException("User not found"));
        if (actor.getRole() != Role.ORGANIZER && actor.getRole() != Role.ADMIN) {
            throw new ForbiddenException("Only organizers or admins can view the organizer dashboard");
        }

        boolean isAdmin = actor.getRole() == Role.ADMIN;
        List<Tournament> tournaments = isAdmin
                ? tournamentRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"))
                : tournamentRepository.findByOwner(actor).stream()
                        .sorted(Comparator.comparing(Tournament::getCreatedAt,
                                Comparator.nullsLast(Comparator.reverseOrder())))
                        .toList();

        long totalTournaments = isAdmin ? tournamentRepository.count() : tournamentRepository.countByOwner(actor);
        long totalEvents = isAdmin ? eventRepository.count() : eventRepository.countByTournamentOwner(actor);
        long completedEvents = isAdmin
                ? eventRepository.countByStatus(EventStatus.COMPLETED)
                : eventRepository.countByTournamentOwnerAndStatus(actor, EventStatus.COMPLETED);
        long activeEvents = Math.max(0, totalEvents - completedEvents);
        long totalTeams = isAdmin ? teamRepository.count() : teamRepository.countByEventTournamentOwner(actor);
        long totalMatches = isAdmin
                ? matchRepository.countByStatusNot(MatchStatus.SKIPPED)
                : matchRepository.countByEventTournamentOwnerAndStatusNot(actor, MatchStatus.SKIPPED);
        long completedMatches = isAdmin
                ? matchRepository.countByStatusIn(PLAYED_STATUSES)
                : matchRepository.countByEventTournamentOwnerAndStatusIn(actor, PLAYED_STATUSES);
        long assignedRefereesCount = isAdmin
                ? eventRefereeRepository.countDistinctReferees()
                : eventRefereeRepository.countDistinctRefereesByTournamentOwner(actor);

        List<OrganizerDashboardResponse.TournamentWithEvents> tree = tournaments.stream()
                .map(tournament -> {
                    List<EventSummaryResponse> eventSummaries = tournament.getEvents().stream()
                            .map(eventMapper::toSummaryResponse)
                            .toList();
                    return OrganizerDashboardResponse.TournamentWithEvents.builder()
                            .tournament(tournamentMapper.toResponse(tournament))
                            .events(eventSummaries)
                            .build();
                })
                .toList();

        return OrganizerDashboardResponse.builder()
                .totalTournaments(totalTournaments)
                .totalEvents(totalEvents)
                .activeEvents(activeEvents)
                .completedEvents(completedEvents)
                .totalTeams(totalTeams)
                .totalMatches(totalMatches)
                .completedMatches(completedMatches)
                .assignedRefereesCount(assignedRefereesCount)
                .tournaments(tree)
                .build();
    }
}
