package com.example.backend.tournament.service.impl;

import com.example.backend.enums.Role;
import com.example.backend.event.dto.response.EventSummaryResponse;
import com.example.backend.event.entity.Event;
import com.example.backend.event.mapper.EventMapper;
import com.example.backend.exception.ForbiddenException;
import com.example.backend.exception.ValidationException;
import com.example.backend.tournament.dto.request.CreateTournamentRequest;
import com.example.backend.tournament.dto.request.UpdateTournamentRequest;
import com.example.backend.tournament.dto.response.TournamentResponse;
import com.example.backend.tournament.entity.Tournament;
import com.example.backend.tournament.mapper.TournamentMapper;
import com.example.backend.tournament.repository.TournamentRepository;
import com.example.backend.user.entity.User;
import com.example.backend.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TournamentServiceImplTest {

    private final TournamentRepository tournamentRepository = mock(TournamentRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final ModelMapper modelMapper = mock(ModelMapper.class);
    private final TournamentMapper tournamentMapper = mock(TournamentMapper.class);
    private final EventMapper eventMapper = mock(EventMapper.class);
    private final TournamentServiceImpl service =
            new TournamentServiceImpl(tournamentRepository, userRepository, modelMapper, tournamentMapper, eventMapper);

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"USER", "REFEREE"})
    void createTournamentThrowsForNonOrganizerRoles(Role role) {
        User user = User.builder().username("bob").role(role).build();
        when(userRepository.findByUsername("bob")).thenReturn(Optional.of(user));

        assertThrows(ForbiddenException.class,
                () -> service.createTournament(new CreateTournamentRequest(), "bob"));
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"ORGANIZER", "ADMIN"})
    void createTournamentSucceedsForOrganizerAndAdmin(Role role) {
        User user = User.builder().username("bob").role(role).build();
        when(userRepository.findByUsername("bob")).thenReturn(Optional.of(user));
        when(modelMapper.map(any(), eq(Tournament.class))).thenReturn(new Tournament());
        when(tournamentRepository.save(any(Tournament.class))).thenAnswer(inv -> inv.getArgument(0));

        assertDoesNotThrow(() -> service.createTournament(new CreateTournamentRequest(), "bob"));
    }

    @Test
    void createTournamentRejectsEndDateBeforeStartDate() {
        User org = User.builder().username("bob").role(Role.ORGANIZER).build();
        when(userRepository.findByUsername("bob")).thenReturn(Optional.of(org));
        CreateTournamentRequest req = new CreateTournamentRequest();
        req.setName("Open");
        req.setStartDate(LocalDate.of(2026, 6, 10));
        req.setEndDate(LocalDate.of(2026, 6, 5));

        assertThrows(ValidationException.class, () -> service.createTournament(req, "bob"));
    }

    @Test
    void getTournamentsReturnsAllForAdminAndOwnForOrganizer() {
        User admin = User.builder().username("root").role(Role.ADMIN).build();
        User org = User.builder().username("org").role(Role.ORGANIZER).build();
        Tournament t = Tournament.builder().id(UUID.randomUUID()).name("Open").owner(org).build();
        PageRequest pageable = PageRequest.of(0, 20);

        when(userRepository.findByUsername("root")).thenReturn(Optional.of(admin));
        when(userRepository.findByUsername("org")).thenReturn(Optional.of(org));
        when(tournamentRepository.findAllFiltered("", pageable)).thenReturn(new PageImpl<>(List.of(t), pageable, 1));
        when(tournamentRepository.findByOwnerFiltered(org, "", pageable)).thenReturn(new PageImpl<>(List.of(t), pageable, 1));
        when(tournamentMapper.toResponse(t)).thenReturn(new TournamentResponse());

        assertEquals(1, service.getTournaments(null, pageable, "root").getTotalElements());
        assertEquals(1, service.getTournaments(null, pageable, "org").getTotalElements());
        verify(tournamentRepository).findAllFiltered("", pageable);
        verify(tournamentRepository).findByOwnerFiltered(org, "", pageable);
    }

    @Test
    void updateTournamentClearsDescriptionAndUpdatesDates() {
        User org = User.builder().username("org").role(Role.ORGANIZER).build();
        UUID id = UUID.randomUUID();
        Tournament t = Tournament.builder().id(id).name("Old").description("Desc").owner(org).build();
        when(tournamentRepository.findById(id)).thenReturn(Optional.of(t));
        when(userRepository.findByUsername("org")).thenReturn(Optional.of(org));
        when(tournamentRepository.save(any(Tournament.class))).thenAnswer(inv -> inv.getArgument(0));
        when(tournamentMapper.toResponse(any(Tournament.class))).thenReturn(new TournamentResponse());

        UpdateTournamentRequest req = new UpdateTournamentRequest();
        req.setDescription("   ");
        req.setStartDate(LocalDate.of(2026, 7, 1));
        req.setEndDate(LocalDate.of(2026, 7, 3));

        service.updateTournament(id, req, "org");

        assertNull(t.getDescription());
        assertEquals(LocalDate.of(2026, 7, 1), t.getStartDate());
        assertEquals(LocalDate.of(2026, 7, 3), t.getEndDate());
    }

    @Test
    void getEventsUsesEventMapperSummaryInsteadOfRawModelMapper() {
        UUID tournamentId = UUID.randomUUID();
        Event event = new Event();
        event.setId(UUID.randomUUID());
        event.setName("Men's Doubles");

        Tournament tournament = Tournament.builder()
                .id(tournamentId)
                .name("Open")
                .events(List.of(event))
                .build();
        EventSummaryResponse mapped = EventSummaryResponse.builder()
                .id(event.getId())
                .name(event.getName())
                .teamCount(8)
                .poolCount(2)
                .build();

        when(tournamentRepository.findById(tournamentId)).thenReturn(Optional.of(tournament));
        when(eventMapper.toSummaryResponse(event)).thenReturn(mapped);

        List<EventSummaryResponse> result = service.getEvents(tournamentId);

        assertEquals(List.of(mapped), result);
        verify(eventMapper).toSummaryResponse(event);
        verify(modelMapper, never()).map(eq(event), any());
    }

    @Test
    void demotedOrganizerCannotListUpdateOrDeleteOwnedTournament() {
        User demoted = User.builder().id(UUID.randomUUID()).username("exorg").role(Role.USER).build();
        UUID id = UUID.randomUUID();
        Tournament t = Tournament.builder().id(id).name("Open").owner(demoted).build();
        when(userRepository.findByUsername("exorg")).thenReturn(Optional.of(demoted));
        when(tournamentRepository.findById(id)).thenReturn(Optional.of(t));

        assertThrows(ForbiddenException.class,
                () -> service.getTournaments(null, PageRequest.of(0, 20), "exorg"));
        assertThrows(ForbiddenException.class,
                () -> service.updateTournament(id, new UpdateTournamentRequest(), "exorg"));
        assertThrows(ForbiddenException.class,
                () -> service.deleteTournament(id, "exorg"));
    }
}
