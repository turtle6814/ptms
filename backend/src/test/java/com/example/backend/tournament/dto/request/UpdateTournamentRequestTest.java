package com.example.backend.tournament.dto.request;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UpdateTournamentRequestTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void blankName_isRejected() {
        UpdateTournamentRequest request = new UpdateTournamentRequest();
        request.setName("");

        Set<ConstraintViolation<UpdateTournamentRequest>> violations = validator.validate(request);

        assertEquals(1, violations.size());
        assertEquals("Tournament name must be between 1 and 255 characters",
                violations.iterator().next().getMessage());
    }

    @Test
    void nullName_isAllowed_becauseItMeansLeaveNameUnchangedOnPartialUpdate() {
        UpdateTournamentRequest request = new UpdateTournamentRequest();
        request.setName(null);

        Set<ConstraintViolation<UpdateTournamentRequest>> violations = validator.validate(request);

        assertTrue(violations.isEmpty());
    }

    @Test
    void whitespaceOnlyName_isRejected() {
        UpdateTournamentRequest request = new UpdateTournamentRequest();
        request.setName("   ");

        Set<ConstraintViolation<UpdateTournamentRequest>> violations = validator.validate(request);

        assertEquals(1, violations.size());
        assertEquals("Tournament name must be between 1 and 255 characters",
                violations.iterator().next().getMessage());
    }
}
