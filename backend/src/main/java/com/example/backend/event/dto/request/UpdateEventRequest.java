package com.example.backend.event.dto.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateEventRequest {

    @Pattern(regexp = ".*\\S.*", message = "Event name must not be blank")
    @Size(min = 1, max = 255, message = "Event name must be between 1 and 255 characters")
    private String name;
}
