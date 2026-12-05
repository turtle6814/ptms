package com.example.backend.tournament.service.impl;

import com.example.backend.base.BaseService;
import com.example.backend.dto.PageResponse;
import com.example.backend.enums.Role;
import com.example.backend.event.dto.response.EventSummaryResponse;
import com.example.backend.event.mapper.EventMapper;
import com.example.backend.exception.ForbiddenException;
import com.example.backend.exception.NotFoundException;
import com.example.backend.exception.ValidationException;
import com.example.backend.tournament.dto.request.CreateTournamentRequest;
import com.example.backend.tournament.dto.request.UpdateTournamentRequest;
import com.example.backend.tournament.dto.response.TournamentResponse;
import com.example.backend.tournament.entity.Tournament;
import com.example.backend.tournament.mapper.TournamentMapper;
import com.example.backend.tournament.repository.TournamentRepository;
import com.example.backend.tournament.service.TournamentService;
import com.example.backend.user.entity.User;
import com.example.backend.user.repository.UserRepository;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class TournamentServiceImpl extends BaseService<Tournament, UUID, TournamentResponse> implements TournamentService {

    private final TournamentRepository tournamentRepository;
    private final UserRepository userRepository;
    private final ModelMapper modelMapper;
    private final TournamentMapper tournamentMapper;
    private final EventMapper eventMapper;

    public TournamentServiceImpl(TournamentRepository tournamentRepository, UserRepository userRepository,
                                  ModelMapper modelMapper, TournamentMapper tournamentMapper,
                                  EventMapper eventMapper) {
        super(tournamentRepository, tournamentMapper::toResponse, "Tournament", userRepository);
        this.tournamentRepository = tournamentRepository;
        this.userRepository = userRepository;
        this.modelMapper = modelMapper;
        this.tournamentMapper = tournamentMapper;
        this.eventMapper = eventMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<TournamentResponse> getTournaments(String search, Pageable pageable, String username) {
        User actor = userRepository.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("User not found"));
        if (actor.getRole() != Role.ORGANIZER && actor.getRole() != Role.ADMIN) {
            throw new ForbiddenException("Only organizers or admins can view managed tournaments");
        }
        String pattern = (search == null || search.isBlank()) ? "" : "%" + search.trim().toLowerCase() + "%";
        Page<Tournament> page = actor.getRole() == Role.ADMIN
                ? tournamentRepository.findAllFiltered(pattern, pageable)
                : tournamentRepository.findByOwnerFiltered(actor, pattern, pageable);
        return PageResponse.from(page.map(tournamentMapper::toResponse));
    }

    @Override
    @Transactional(readOnly = true)
    public TournamentResponse getTournamentById(UUID id) {
        return getById(id);
    }

    @Override
    @Transactional
    public TournamentResponse createTournament(CreateTournamentRequest request, String username) {
        User owner = userRepository.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("User not found"));
        requireOrganizer(owner);
        validateDates(request.getStartDate(), request.getEndDate());

        Tournament tournament = modelMapper.map(request, Tournament.class);
        tournament.setName(request.getName() != null ? request.getName().trim() : null);
        if (request.getDescription() != null) {
            String trimmedDesc = request.getDescription().trim();
            tournament.setDescription(trimmedDesc.isEmpty() ? null : trimmedDesc);
        }
        tournament.setStartDate(request.getStartDate());
        tournament.setEndDate(request.getEndDate());
        tournament.setOwner(owner);
        Tournament savedTournament = save(tournament);
        return tournamentMapper.toResponse(savedTournament);
    }

    @Override
    @Transactional
    public TournamentResponse updateTournament(UUID id, UpdateTournamentRequest request, String username) {
        Tournament tournament = findByIdOrThrow(id);
        verifyOwnership(tournament, username);

        if (request.getName() != null) {
            tournament.setName(request.getName().trim());
        }
        if (request.getDescription() != null) {
            String trimmedDesc = request.getDescription().trim();
            tournament.setDescription(trimmedDesc.isEmpty() ? null : trimmedDesc);
        }
        LocalDate nextStart = request.getStartDate() != null ? request.getStartDate() : tournament.getStartDate();
        LocalDate nextEnd = request.getEndDate() != null ? request.getEndDate() : tournament.getEndDate();
        validateDates(nextStart, nextEnd);
        if (request.getStartDate() != null) {
            tournament.setStartDate(request.getStartDate());
        }
        if (request.getEndDate() != null) {
            tournament.setEndDate(request.getEndDate());
        }

        Tournament updatedTournament = save(tournament);
        return tournamentMapper.toResponse(updatedTournament);
    }

    @Override
    @Transactional
    public void deleteTournament(UUID id, String username) {
        Tournament tournament = findByIdOrThrow(id);
        verifyOwnership(tournament, username);
        deleteById(id);
    }

    private void requireOrganizer(User user) {
        if (user.getRole() != Role.ORGANIZER && user.getRole() != Role.ADMIN) {
            throw new ForbiddenException("Only organizers or admins can create tournaments");
        }
    }

    private void validateDates(LocalDate startDate, LocalDate endDate) {
        if (startDate != null && endDate != null && endDate.isBefore(startDate)) {
            throw new ValidationException("End date cannot be before start date");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<EventSummaryResponse> getEvents(UUID tournamentId) {
        Tournament tournament = findByIdOrThrow(tournamentId);
        return tournament.getEvents().stream()
                .map(eventMapper::toSummaryResponse)
                .collect(Collectors.toList());
    }
}
