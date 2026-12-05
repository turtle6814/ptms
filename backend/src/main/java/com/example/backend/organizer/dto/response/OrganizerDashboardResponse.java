package com.example.backend.organizer.dto.response;

import com.example.backend.event.dto.response.EventSummaryResponse;
import com.example.backend.tournament.dto.response.TournamentResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrganizerDashboardResponse {
    private long totalTournaments;
    private long totalEvents;
    private long activeEvents;
    private long completedEvents;
    private long totalTeams;
    private long totalMatches;
    private long completedMatches;
    private long assignedRefereesCount;
    private List<TournamentWithEvents> tournaments;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TournamentWithEvents {
        private TournamentResponse tournament;
        private List<EventSummaryResponse> events;
    }
}
