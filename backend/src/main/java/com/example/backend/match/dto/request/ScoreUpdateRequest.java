package com.example.backend.match.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ScoreUpdateRequest {
    @NotNull(message = "Team 1 score is required")
    @Min(value = 0, message = "Scores cannot be negative")
    private Integer team1Score;

    @NotNull(message = "Team 2 score is required")
    @Min(value = 0, message = "Scores cannot be negative")
    private Integer team2Score;
}
