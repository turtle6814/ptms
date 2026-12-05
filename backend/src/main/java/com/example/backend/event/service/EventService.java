package com.example.backend.event.service;

import com.example.backend.dto.PageResponse;
import com.example.backend.enums.EventStatus;
import com.example.backend.event.dto.request.CreateEventRequest;
import com.example.backend.event.dto.request.UpdateEventRequest;
import com.example.backend.event.dto.response.EventRefereeResponse;
import com.example.backend.event.dto.response.EventResponse;
import com.example.backend.event.dto.response.EventSummaryResponse;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface EventService {
    PageResponse<EventSummaryResponse> getEvents(EventStatus status, UUID tournamentId, Pageable pageable, String username);

    EventResponse getEventById(UUID id);

    EventResponse createEvent(UUID tournamentId, CreateEventRequest request, String username);

    EventResponse updateEvent(UUID id, UpdateEventRequest request, String username);

    void deleteEvent(UUID id, String username);

    List<EventRefereeResponse> getReferees(UUID eventId, String actingUsername);

    EventRefereeResponse assignReferee(UUID eventId, UUID userId, String actingUsername);

    void unassignReferee(UUID eventId, UUID userId, String actingUsername);

    List<EventSummaryResponse> getAssignedEvents(String username);
}
