package com.dlight.atlasassist.exception;

import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.lang.Nullable;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Maps every exception to an {@link ApiErrorResponse}.
 *
 * <p>Extending {@link ResponseEntityExceptionHandler} gives every Spring MVC
 * exception its proper status (405, 406, 415, missing parameters, ...) instead
 * of falling through to the catch-all 500. Messages returned to clients are
 * either written here or come from Spring's standard, non-sensitive details;
 * internal exception messages are never returned.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log =
            LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private static final String VALIDATION_FAILED = "Request validation failed";

    // ------------------------------------------------------------------
    // Application exceptions
    // ------------------------------------------------------------------

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNotFound(ResourceNotFoundException exception) {
        return respond(ApiErrorResponse.of(
                HttpStatus.NOT_FOUND,
                "Resource Not Found",
                exception.getMessage()
        ));
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ApiErrorResponse> handleConflict(ConflictException exception) {
        return respond(ApiErrorResponse.of(HttpStatus.CONFLICT, exception.getMessage()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleDataIntegrityViolation(
            DataIntegrityViolationException exception) {

        // Log the constraint name only: the full message can contain row values.
        log.warn("Database constraint violated: {}", constraintName(exception));

        return respond(ApiErrorResponse.of(
                HttpStatus.CONFLICT,
                "The request conflicts with an existing resource"
        ));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleConstraintViolation(
            ConstraintViolationException exception) {

        Map<String, String> errors = new LinkedHashMap<>();
        exception.getConstraintViolations().forEach(violation -> errors.putIfAbsent(
                violation.getPropertyPath().toString(),
                violation.getMessage()
        ));

        return respond(ApiErrorResponse.validation(VALIDATION_FAILED, errors));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleUnexpectedException(Exception exception) {
        log.error("Unexpected application exception", exception);

        return respond(ApiErrorResponse.of(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "An unexpected error occurred"
        ));
    }

    // ------------------------------------------------------------------
    // Spring MVC exceptions with a custom body
    // ------------------------------------------------------------------

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {

        Map<String, String> errors = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors().forEach(error -> errors.putIfAbsent(
                error.getField(),
                error.getDefaultMessage()
        ));

        return respond(ApiErrorResponse.validation(VALIDATION_FAILED, errors), headers);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException exception,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {

        // Constraint violations on @PathVariable / @RequestParam arguments.
        Map<String, String> errors = new LinkedHashMap<>();
        exception.getParameterValidationResults().forEach(result -> {
            String parameter = result.getMethodParameter().getParameterName();
            result.getResolvableErrors().stream()
                    .map(MessageSourceResolvable::getDefaultMessage)
                    .findFirst()
                    .ifPresent(message -> errors.putIfAbsent(
                            parameter != null ? parameter : "parameter",
                            message
                    ));
        });

        return respond(ApiErrorResponse.validation(VALIDATION_FAILED, errors), headers);
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(
            TypeMismatchException exception,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {

        String parameter = exception instanceof MethodArgumentTypeMismatchException mismatch
                ? mismatch.getName()
                : exception.getPropertyName();

        return respond(
                ApiErrorResponse.of(
                        HttpStatus.BAD_REQUEST,
                        "Invalid value supplied for parameter: " + parameter
                ),
                headers
        );
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException exception,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {

        return respond(
                ApiErrorResponse.of(HttpStatus.BAD_REQUEST, "Request body is invalid or malformed"),
                headers
        );
    }

    @Override
    protected ResponseEntity<Object> handleNoResourceFoundException(
            NoResourceFoundException exception,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {

        return respond(
                ApiErrorResponse.of(
                        HttpStatus.NOT_FOUND,
                        "The requested endpoint or resource was not found"
                ),
                headers
        );
    }

    /**
     * Every other Spring MVC exception (405, 406, 415, missing parameter or
     * header, ...) ends here. Keeps the status and headers Spring chose, such as
     * {@code Allow} on a 405, and uses Spring's standard detail message.
     */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception exception,
            @Nullable Object body,
            HttpHeaders headers,
            HttpStatusCode statusCode,
            WebRequest request) {

        if (request instanceof ServletWebRequest servletRequest
                && servletRequest.getResponse() != null
                && servletRequest.getResponse().isCommitted()) {
            return null;
        }

        if (statusCode.is5xxServerError()) {
            log.error("Request failed with status {}", statusCode.value(), exception);
        }

        String detail = body instanceof ProblemDetail problem && problem.getDetail() != null
                ? problem.getDetail()
                : ApiErrorResponse.of(statusCode, null).title();

        return new ResponseEntity<>(ApiErrorResponse.of(statusCode, detail), headers, statusCode);
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private static ResponseEntity<ApiErrorResponse> respond(ApiErrorResponse body) {
        return ResponseEntity.status(body.status()).body(body);
    }

    /** For the overridden Spring MVC handlers, whose signature returns {@code ResponseEntity<Object>}. */
    private static ResponseEntity<Object> respond(ApiErrorResponse body, HttpHeaders headers) {
        return ResponseEntity.status(body.status()).headers(headers).body(body);
    }

    private static String constraintName(DataIntegrityViolationException exception) {
        Throwable cause = exception.getCause();
        if (cause instanceof org.hibernate.exception.ConstraintViolationException violation
                && violation.getConstraintName() != null) {
            return violation.getConstraintName();
        }
        return "unknown";
    }
}
