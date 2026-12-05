package com.example.backend.match.dto.request;

import com.example.backend.enums.MatchStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

@Data
public class ForfeitRequest {
    @NotNull(message = "Winner ID is required")
    private UUID winnerId;

    @NotNull(message = "Forfeit status is required")
    private MatchStatus status;
}
