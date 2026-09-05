package com.example.backend.tournament.dto.request;

import jakarta.validation.constraints.Size;
import lombok.Data;
import java.time.LocalDate;

@Data
public class UpdateTournamentRequest {
    @Size(min = 1, max = 255, message = "Tournament name must be between 1 and 255 characters")
    private String name;
    private String description;
    private LocalDate startDate;
    private LocalDate endDate;
}
