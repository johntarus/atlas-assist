package com.dlight.atlasassist.exception;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks the handler directly for failures that are hard to trigger over HTTP,
 * in particular that internal exception messages never reach the client.
 */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void unexpectedExceptionReturnsGeneric500WithoutInternalMessage() {
        ResponseEntity<ApiErrorResponse> response = handler.handleUnexpectedException(
                new RuntimeException("connection to db-internal-01:5432 refused"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().detail()).isEqualTo("An unexpected error occurred");
        assertThat(response.getBody().detail()).doesNotContain("db-internal");
    }

    @Test
    void illegalArgumentIsTreatedAsServerErrorNotEchoedAsBadRequest() {
        // Previously mapped to 400 with the raw message; an IllegalArgumentException
        // inside the service is a bug, not a client mistake.
        ResponseEntity<ApiErrorResponse> response = handler.handleUnexpectedException(
                new IllegalArgumentException("Support case and investigation must belong to the same tenant"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().detail()).doesNotContain("tenant");
    }

    @Test
    void dataIntegrityViolationReturns409WithoutDatabaseDetails() {
        ResponseEntity<ApiErrorResponse> response = handler.handleDataIntegrityViolation(
                new DataIntegrityViolationException(
                        "duplicate key value violates unique constraint",
                        new SQLException("Key (tenant, idempotency_key)=(TENANT_A, demo-001) already exists")));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().detail())
                .isEqualTo("The request conflicts with an existing resource")
                .doesNotContain("idempotency_key");
    }

    @Test
    void conflictReturns409WithMessage() {
        ResponseEntity<ApiErrorResponse> response =
                handler.handleConflict(new ConflictException("Already exists"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().title()).isEqualTo("Conflict");
        assertThat(response.getBody().detail()).isEqualTo("Already exists");
        assertThat(response.getBody().timestamp()).isNotNull();
        assertThat(response.getBody().validationErrors()).isNull();
    }

    @Test
    void resourceNotFoundReturns404() {
        ResponseEntity<ApiErrorResponse> response =
                handler.handleNotFound(new ResourceNotFoundException("Account not found"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().title()).isEqualTo("Resource Not Found");
        assertThat(response.getBody().detail()).isEqualTo("Account not found");
    }
}
