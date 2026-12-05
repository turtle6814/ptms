package com.example.backend.organizer.service.impl;

import com.example.backend.enums.EventStatus;
import com.example.backend.enums.MatchStatus;
import com.example.backend.enums.Role;
import com.example.backend.event.dto.response.EventSummaryResponse;
import com.example.backend.event.entity.Event;
import com.example.backend.event.mapper.EventMapper;
import com.example.backend.event.repository.EventRefereeRepository;
import com.example.backend.event.repository.EventRepository;
import com.example.backend.event.repository.TeamRepository;
import com.example.backend.exception.ForbiddenException;
import com.example.backend.match.repository.MatchRepository;
import com.example.backend.tournament.dto.response.TournamentResponse;
import com.example.backend.tournament.entity.Tournament;
import com.example.backend.tournament.mapper.TournamentMapper;
import com.example.backend.tournament.repository.TournamentRepository;
import com.example.backend.user.entity.User;
import com.example.backend.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrganizerServiceImplTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final TournamentRepository tournamentRepository = mock(TournamentRepository.class);
    private final EventRepository eventRepository = mock(EventRepository.class);
    private final TeamRepository teamRepository = mock(TeamRepository.class);
    private final MatchRepository matchRepository = mock(MatchRepository.class);
    private final EventRefereeRepository eventRefereeRepository = mock(EventRefereeRepository.class);
    private final TournamentMapper tournamentMapper = mock(TournamentMapper.class);
    private final EventMapper eventMapper = mock(EventMapper.class);

    private final OrganizerServiceImpl service = new OrganizerServiceImpl(
            userRepository, tournamentRepository, eventRepository, teamRepository,
            matchRepository, eventRefereeRepository, tournamentMapper, eventMapper);

    @Test
    void rejectsPlainUserAndReferee() {
        User plain = User.builder().username("u").role(Role.USER).build();
        when(userRepository.findByUsername("u")).thenReturn(Optional.of(plain));

        assertThrows(ForbiddenException.class, () -> service.getDashboard("u"));
    }

    @Test
    void scopesDashboardToOwnerForOrganizerAndGlobalForAdmin() {
        User org = User.builder().id(UUID.randomUUID()).username("org").role(Role.ORGANIZER).build();
        User admin = User.builder().id(UUID.randomUUID()).username("admin").role(Role.ADMIN).build();

        Event event = new Event();
        event.setId(UUID.randomUUID());
        Tournament t = Tournament.builder().id(UUID.randomUUID()).name("Open").owner(org).events(List.of(event)).build();

        when(userRepository.findByUsername("org")).thenReturn(Optional.of(org));
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(tournamentRepository.findByOwner(org)).thenReturn(List.of(t));
        when(tournamentRepository.findAll(any(Sort.class))).thenReturn(List.of(t));
        when(tournamentRepository.countByOwner(org)).thenReturn(1L);
        when(tournamentRepository.count()).thenReturn(2L);
        when(eventRepository.countByTournamentOwner(org)).thenReturn(3L);
        when(eventRepository.countByTournamentOwnerAndStatus(org, EventStatus.COMPLETED)).thenReturn(1L);
        when(eventRepository.count()).thenReturn(5L);
        when(eventRepository.countByStatus(EventStatus.COMPLETED)).thenReturn(2L);
        when(matchRepository.countByEventTournamentOwnerAndStatusNot(org, MatchStatus.SKIPPED)).thenReturn(5L);
        when(matchRepository.countByEventTournamentOwnerAndStatusIn(any(), any())).thenReturn(5L);
        when(matchRepository.countByStatusNot(MatchStatus.SKIPPED)).thenReturn(10L);
        when(matchRepository.countByStatusIn(any())).thenReturn(8L);
        when(tournamentMapper.toResponse(t)).thenReturn(new TournamentResponse());
        when(eventMapper.toSummaryResponse(event)).thenReturn(new EventSummaryResponse());

        var orgDash = service.getDashboard("org");
        assertEquals(1L, orgDash.getTotalTournaments());
        assertEquals(2L, orgDash.getActiveEvents());
        assertEquals(5L, orgDash.getTotalMatches());
        assertEquals(5L, orgDash.getCompletedMatches());
        assertEquals(1, orgDash.getTournaments().size());

        var adminDash = service.getDashboard("admin");
        assertEquals(2L, adminDash.getTotalTournaments());
        assertEquals(3L, adminDash.getActiveEvents());
        assertEquals(10L, adminDash.getTotalMatches());
        assertEquals(8L, adminDash.getCompletedMatches());
        verify(tournamentRepository).findAll(any(Sort.class));
    }
}
