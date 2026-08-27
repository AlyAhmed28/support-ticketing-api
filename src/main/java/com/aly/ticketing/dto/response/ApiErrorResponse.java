package com.aly.ticketing.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * The single error shape returned by every failure in the API.
 *
 * <p>One consistent envelope means a client writes one error handler. Without it, a
 * validation failure, a missing ticket and an illegal transition each arrive in a different
 * format and the client ends up with three parsers.
 *
 * <p>{@code @JsonInclude(NON_NULL)} omits {@code fieldErrors} and {@code allowedTransitions}
 * from the JSON when they are not relevant, rather than emitting {@code null}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,

        /** Populated only for validation failures: one entry per rejected field. */
        List<FieldValidationError> fieldErrors,

        /**
         * Populated only for an illegal status transition, so the caller is told what it
         * <em>could</em> have done instead of merely being refused.
         */
        Map<String, Object> details
) {

    public record FieldValidationError(String field, String message) {
    }

    public static ApiErrorResponse of(int status, String error, String message, String path) {
        return new ApiErrorResponse(Instant.now(), status, error, message, path, null, null);
    }

    public static ApiErrorResponse withFieldErrors(int status, String error, String message,
                                                   String path, List<FieldValidationError> fieldErrors) {
        return new ApiErrorResponse(Instant.now(), status, error, message, path, fieldErrors, null);
    }

    public static ApiErrorResponse withDetails(int status, String error, String message,
                                               String path, Map<String, Object> details) {
        return new ApiErrorResponse(Instant.now(), status, error, message, path, null, details);
    }
}
