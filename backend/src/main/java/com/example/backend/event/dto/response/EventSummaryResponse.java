package com.example.backend.event.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EventSummaryResponse {
    private UUID id;
    private UUID tournamentId;
    private String tournamentName;
    private String name;
    private String status;
    private String format;
    private int advancementPerPool;
    private int wildcardCount;
    private long poolCount;
    private long teamCount;
    private long matchCount;
    private long completedMatchCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
