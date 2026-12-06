package com.dlight.atlasassist.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

import java.time.Instant;
import java.util.Map;

/**
 * The single error body returned by the API: by {@link GlobalExceptionHandler}
 * for controller errors and by the security configuration for 401 and 403.
 */
@Schema(name = "ApiError", description = "Error response body")
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiErrorResponse(

        @Schema(example = "Conflict")
        String title,

        @Schema(example = "409")
        int status,

        @Schema(example = "The idempotency key has already been used with a different payload")
        String detail,

        Instant timestamp,

        @Schema(
                description = "Field or parameter errors; present only on validation failures",
                example = "{\"paymentReference\": \"Payment reference is required\"}",
                nullable = true
        )
        Map<String, String> validationErrors
) {

    public static ApiErrorResponse of(HttpStatusCode status, String detail) {
        return of(status, titleFor(status), detail);
    }

    public static ApiErrorResponse of(HttpStatusCode status, String title, String detail) {
        return new ApiErrorResponse(title, status.value(), detail, Instant.now(), null);
    }

    public static ApiErrorResponse validation(String detail, Map<String, String> validationErrors) {
        HttpStatus status = HttpStatus.BAD_REQUEST;
        return new ApiErrorResponse(
                status.getReasonPhrase(),
                status.value(),
                detail,
                Instant.now(),
                validationErrors
        );
    }

    private static String titleFor(HttpStatusCode status) {
        HttpStatus known = HttpStatus.resolve(status.value());
        return known != null ? known.getReasonPhrase() : "Error";
    }
}
