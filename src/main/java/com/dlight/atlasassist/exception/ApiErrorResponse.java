package com.dlight.atlasassist.exception;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.Map;

/**
 * OpenAPI description of the error body returned by {@link GlobalExceptionHandler}.
 * Used in {@code @ApiResponse} annotations only; keep it in step with that handler.
 */
@Schema(name = "ApiError", description = "Error response body")
public record ApiErrorResponse(

        @Schema(example = "Conflict")
        String title,

        @Schema(example = "409")
        int status,

        @Schema(example = "The idempotency key has already been used with a different payload")
        String detail,

        Instant timestamp,

        @Schema(
                description = "Field-level errors; present only on request-body validation failures",
                example = "{\"paymentReference\": \"Payment reference is required\"}",
                nullable = true
        )
        Map<String, String> validationErrors
) {}
