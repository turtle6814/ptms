package com.example.backend.event.dto.response;

import lombok.Data;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Data
public class EventResponse {
    private UUID id;
    private UUID tournamentId;
    private String name;
    private String status;
    private String format;
    private int advancementPerPool;
    private int wildcardCount;
    private List<TeamResponse> teams = new ArrayList<>();
    private List<PoolResponse> pools = new ArrayList<>();
    private EliminationBracketResponse eliminationBracket;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
