package com.example.backend.exception;

import com.example.backend.dto.ApiResponse;
import com.example.backend.tournament.entity.Tournament;
import jakarta.persistence.RollbackException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void handleConstraintViolation_returnsActualViolationMessageInsteadOfGenericFallback() {
        Tournament tournament = new Tournament();
        tournament.setName("x".repeat(300));

        Set<ConstraintViolation<Tournament>> violations = validator.validate(tournament);
        ConstraintViolationException ex = new ConstraintViolationException(violations);

        ResponseEntity<ApiResponse<Void>> response = handler.handleConstraintViolation(ex);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("Tournament name must be between 1 and 255 characters", response.getBody().getError());
    }

    @Test
    void handleTransactionSystemException_unwrapsConstraintViolationFromFlushOnCommit() {
        // Reproduces what Spring actually throws: entity-level Bean Validation runs at
        // flush-on-commit time (inside SimpleJpaRepository.save()'s own @Transactional boundary,
        // not inside the calling service method), so the ConstraintViolationException arrives
        // wrapped as JPA RollbackException -> Spring TransactionSystemException, not bare.
        Tournament tournament = new Tournament();
        tournament.setName("valid name");
        tournament.setDescription("x".repeat(70000));

        Set<ConstraintViolation<Tournament>> violations = validator.validate(tournament);
        ConstraintViolationException cve = new ConstraintViolationException(violations);
        RollbackException rollbackException = new RollbackException("Error while committing the transaction", cve);
        TransactionSystemException ex = new TransactionSystemException("Could not commit JPA transaction", rollbackException);

        ResponseEntity<ApiResponse<Void>> response = handler.handleTransactionSystemException(ex);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("Description must not exceed 65535 characters", response.getBody().getError());
    }

    @Test
    void handleNoResourceFound_returns404InsteadOf500() {
        NoResourceFoundException ex = new NoResourceFoundException(HttpMethod.GET, "api/v1/does-not-exist", "");

        ResponseEntity<ApiResponse<Void>> response = handler.handleNoResourceFound(ex);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals("Resource not found", response.getBody().getError());
    }
}
